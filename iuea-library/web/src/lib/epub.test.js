import test from 'node:test';
import assert from 'node:assert/strict';
import { deflateRawSync } from 'node:zlib';
import { fromPercent, resolve, startsWithLine, toPercent, unzip } from './epub.js';

function zip(entries) {
  const parts = [], directory = [];
  let offset = 0;
  for (const [name, text, method] of entries) {
    const data = method ? deflateRawSync(text) : Buffer.from(text), n = Buffer.from(name);
    const local = Buffer.alloc(30), central = Buffer.alloc(46);
    local.writeUInt32LE(0x04034b50, 0); local.writeUInt16LE(n.length, 26); local.writeUInt16LE(3, 28);
    central.writeUInt32LE(0x02014b50, 0); central.writeUInt16LE(method, 10); central.writeUInt32LE(data.length, 20); central.writeUInt16LE(n.length, 28); central.writeUInt32LE(offset, 42);
    parts.push(local, n, Buffer.from('xxx'), data); directory.push(central, n);
    offset += 33 + n.length + data.length;
  }
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(entries.length, 10); end.writeUInt32LE(offset, 16);
  return new Uint8Array(Buffer.concat([...parts, ...directory, end])).buffer;
}

test('unzips stored and compressed files', async () => {
  const files = unzip(zip([['mimetype', 'application/epub+zip', 0], ['a/b.txt', 'Wasuze otya '.repeat(50), 8]]));
  assert.equal(Buffer.from(await files.get('mimetype')()).toString(), 'application/epub+zip');
  assert.equal(Buffer.from(await files.get('a/b.txt')()).toString(), 'Wasuze otya '.repeat(50));
  assert.throws(() => unzip(new ArrayBuffer(40)));
});

test('a saved percentage opens the same place again', () => {
  const sizes = [10, 500, 90, 400];
  for (const [item, frac] of [[0, 0], [1, 0.25], [2, 0.5], [3, 0.99]]) {
    const back = fromPercent(sizes, toPercent(sizes, item, frac));
    assert.equal(back.item, item);
    assert.ok(Math.abs(back.frac - frac) < 1e-9);
  }
  assert.deepEqual(fromPercent(sizes, 100), { item: 3, frac: 1 });
});

test('links and first lines are found whatever the edition looks like', () => {
  assert.deepEqual(resolve('../img/a%20b.png#x', 'OEBPS/text/1.xhtml'), { path: 'OEBPS/img/a b.png', id: 'x' });
  assert.ok(startsWithLine('IT is a truth\n universally acknowledged, that a single man in possession', 'It is a truth universally acknowledged, that a single man'));
  assert.ok(!startsWithLine('Call me Ishmael.', 'It is a truth'));
});
