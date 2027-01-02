/** Opens an EPUB in the browser: a zip of XHTML chapters, their order and a table of contents. */

const utf8 = new TextDecoder();

/** Name to reader, for every file in the zip. Files are unpacked only when asked for. */
export function unzip(buffer) {
  const view = new DataView(buffer);
  let end = buffer.byteLength - 22;
  while (end >= 0 && view.getUint32(end, true) !== 0x06054b50) end--;
  if (end < 0) throw new Error('Not a zip file');
  const files = new Map();
  let at = view.getUint32(end + 16, true);
  for (let i = view.getUint16(end + 10, true); i > 0; i--) {
    const [method, size, nameLength, extra, comment, start] =
      [view.getUint16(at + 10, true), view.getUint32(at + 20, true), view.getUint16(at + 28, true), view.getUint16(at + 30, true), view.getUint16(at + 32, true), view.getUint32(at + 42, true)];
    const name = utf8.decode(new Uint8Array(buffer, at + 46, nameLength));
    files.set(name, async () => {
      const from = start + 30 + view.getUint16(start + 26, true) + view.getUint16(start + 28, true);
      const data = new Uint8Array(buffer, from, size);
      if (method === 0) return data;
      const stream = new Blob([data]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
      return new Uint8Array(await new Response(stream).arrayBuffer());
    });
    at += 46 + nameLength + extra + comment;
  }
  return files;
}

/** "../img/a.png#x" seen from "OEBPS/text/1.xhtml" is file "OEBPS/img/a.png", id "x". */
export function resolve(href, from) {
  const url = new URL(href, `http://book/${from}`);
  return { path: decodeURIComponent(url.pathname.slice(1)), id: decodeURIComponent(url.hash.slice(1)) };
}

/** Where a chapter position sits in the whole book, 0 to 100, weighted by how long each chapter is. */
export function toPercent(sizes, item, frac) {
  const total = sizes.reduce((a, b) => a + b, 0) || 1;
  return (100 * (sizes.slice(0, item).reduce((a, b) => a + b, 0) + frac * sizes[item])) / total;
}

export function fromPercent(sizes, percent) {
  let left = (percent / 100) * sizes.reduce((a, b) => a + b, 0);
  for (let item = 0; item < sizes.length; item++) {
    if (left < sizes[item] || item === sizes.length - 1) return { item, frac: sizes[item] ? Math.min(1, left / sizes[item]) : 0 };
    left -= sizes[item];
  }
  return { item: 0, frac: 0 };
}

const letters = (s) => s.toLowerCase().replace(/[^\p{L}]+/gu, '');

/** True when a paragraph starts with this line, whatever the edition does with capitals, quotes and drop caps. */
export const startsWithLine = (paragraph, line) => letters(paragraph).startsWith(letters(line).slice(0, 40));

const KEEP = new Set('p div span h1 h2 h3 h4 h5 h6 em i b strong small sub sup u s q cite abbr blockquote pre code br hr ul ol li dl dt dd table thead tbody tfoot tr td th caption figure figcaption section article aside header footer a img'.split(' '));
const DROP = new Set('script style head title link meta iframe frame object embed svg math form input button select textarea audio video canvas template noscript base'.split(' '));

/** Copies only plain text markup into our page, so nothing inside a book file can run or restyle Usomi. */
export function clean(source, path, target = document.createDocumentFragment()) {
  for (const node of source.childNodes) {
    if (node.nodeType === 3 || node.nodeType === 4) { target.append(node.data); continue; }
    if (node.nodeType !== 1) continue;
    const tag = node.localName.toLowerCase();
    if (DROP.has(tag)) continue;
    const el = document.createElement(KEEP.has(tag) ? tag : 'span');
    if (node.id) el.dataset.id = node.id;
    if (tag === 'img' && node.getAttribute('src')) {
      el.dataset.src = resolve(node.getAttribute('src'), path).path;
      el.alt = node.getAttribute('alt') ?? '';
    }
    if (tag === 'a' && node.getAttribute('href')) {
      const href = node.getAttribute('href');
      if (/^https?:/i.test(href)) Object.assign(el, { href, target: '_blank', rel: 'noopener noreferrer' });
      else if (!/^[a-z][a-z0-9+.-]*:/i.test(href)) { el.href = '#'; el.dataset.href = href; }
    }
    for (const name of ['colspan', 'rowspan', 'dir', 'lang']) if (node.getAttribute(name)) el.setAttribute(name, node.getAttribute(name));
    clean(node, path, el);
    target.append(el);
  }
  return target;
}

function parse(text, type = 'application/xhtml+xml') {
  const doc = new DOMParser().parseFromString(text, type);
  return doc.querySelector('parsererror') ? new DOMParser().parseFromString(text, 'text/html') : doc;
}

export async function openEpub(buffer) {
  const files = unzip(buffer);
  const read = async (path) => {
    const get = files.get(path);
    if (!get) throw new Error(`Missing ${path}`);
    return utf8.decode(await get());
  };
  const all = (doc, tag) => [...doc.getElementsByTagNameNS('*', tag)];

  const opfPath = all(parse(await read('META-INF/container.xml'), 'text/xml'), 'rootfile')[0].getAttribute('full-path');
  const opf = parse(await read(opfPath), 'text/xml');
  const manifest = new Map(all(opf, 'item').map((i) => [i.getAttribute('id'), {
    path: resolve(i.getAttribute('href'), opfPath).path, type: i.getAttribute('media-type') ?? '', properties: i.getAttribute('properties') ?? '',
  }]));
  const spine = all(opf, 'itemref').map((r) => manifest.get(r.getAttribute('idref'))).filter((i) => i && files.has(i.path));
  const chapters = (await Promise.all(spine.map(async ({ path }) => {
    const body = parse(await read(path)).querySelector('body');
    return { path, body, size: body?.textContent.trim().length ?? 0 };
  }))).filter((c) => c.size > 0);
  if (!chapters.length) throw new Error('Nothing to read');

  const types = new Map([...manifest.values()].map((i) => [i.path, i.type]));
  const urls = new Map();
  return {
    chapters,
    sizes: chapters.map((c) => c.size),
    toc: await contents(manifest, read, all),
    async image(path) {
      if (!urls.has(path) && files.has(path)) urls.set(path, URL.createObjectURL(new Blob([await files.get(path)()], { type: types.get(path) })));
      return urls.get(path);
    },
  };
}

async function contents(manifest, read, all) {
  const items = [...manifest.values()];
  try {
    const nav = items.find((i) => i.properties.split(' ').includes('nav'));
    if (nav) {
      const doc = parse(await read(nav.path));
      const list = [...doc.querySelectorAll('nav')].find((n) => (n.getAttribute('epub:type') ?? 'toc') === 'toc');
      return [...(list?.querySelectorAll('a[href]') ?? [])].map((a) => ({ title: a.textContent.trim(), ...resolve(a.getAttribute('href'), nav.path) }));
    }
    const ncx = items.find((i) => i.type === 'application/x-dtbncx+xml');
    if (!ncx) return [];
    return all(parse(await read(ncx.path), 'text/xml'), 'navPoint').map((p) => ({
      title: all(p, 'text')[0].textContent.trim(), ...resolve(all(p, 'content')[0].getAttribute('src'), ncx.path),
    }));
  } catch {
    return []; // a broken contents page must not stop the book from opening
  }
}
