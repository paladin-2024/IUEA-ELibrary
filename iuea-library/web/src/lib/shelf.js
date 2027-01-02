/** Opening lines copied from the Project Gutenberg editions these books open. */
export const FIRST_LINES = [
  [1342, 'Pride and Prejudice', 'Jane Austen', 'Fiction', 'It is a truth universally acknowledged, that a single man in possession of a good fortune must be in want of a wife.'],
  [2701, 'Moby Dick', 'Herman Melville', 'Fiction', 'Call me Ishmael.'],
  [5200, 'Metamorphosis', 'Franz Kafka', 'Fiction', 'One morning, when Gregor Samsa woke from troubled dreams, he found himself transformed in his bed into a horrible vermin.'],
  [408, 'The Souls of Black Folk', 'W. E. B. Du Bois', 'History', 'Between me and the other world there is ever an unasked question.'],
  [36, 'The War of the Worlds', 'H. G. Wells', 'Fiction', 'No one would have believed in the last years of the nineteenth century that this world was being watched keenly and closely.'],
  [1399, 'Anna Karenina', 'Leo Tolstoy', 'Fiction', 'Happy families are all alike; every unhappy family is unhappy in its own way.'],
  [1661, 'The Adventures of Sherlock Holmes', 'Arthur Conan Doyle', 'Fiction', 'To Sherlock Holmes she is always the woman.'],
  [23, 'Narrative of the Life of Frederick Douglass', 'Frederick Douglass', 'History', 'I was born in Tuckahoe, near Hillsborough, and about twelve miles from Easton, in Talbot county, Maryland.'],
  [64317, 'The Great Gatsby', 'F. Scott Fitzgerald', 'Fiction', 'In my younger and more vulnerable years my father gave me some advice that I’ve been turning over in my mind ever since.'],
  [1260, 'Jane Eyre', 'Charlotte Brontë', 'Fiction', 'There was no possibility of taking a walk that day.'],
  [219, 'Heart of Darkness', 'Joseph Conrad', 'Fiction', 'The Nellie, a cruising yawl, swung to her anchor without a flutter of the sails, and was at rest.'],
  [98, 'A Tale of Two Cities', 'Charles Dickens', 'Fiction', 'It was the best of times, it was the worst of times, it was the age of wisdom, it was the age of foolishness.'],
  [2376, 'Up from Slavery', 'Booker T. Washington', 'History', 'I was born a slave on a plantation in Franklin County, Virginia.'],
  [84, 'Frankenstein', 'Mary Shelley', 'Fiction', 'You will rejoice to hear that no disaster has accompanied the commencement of an enterprise which you have regarded with such evil forebodings.'],
  [11, 'Alice’s Adventures in Wonderland', 'Lewis Carroll', 'Fiction', 'Alice was beginning to get very tired of sitting by her sister on the bank, and of having nothing to do.'],
  [2554, 'Crime and Punishment', 'Fyodor Dostoevsky', 'Fiction', 'On an exceptionally hot evening early in July a young man came out of the garret in which he lodged.'],
  [76, 'Adventures of Huckleberry Finn', 'Mark Twain', 'Fiction', 'You don’t know about me without you have read a book by the name of The Adventures of Tom Sawyer; but that ain’t no matter.'],
].map(([gutenbergId, title, author, category, line]) => ({
  id: `g${gutenbergId}`, gutenbergId, title, author, category, line,
}));

const OURS = new Set(FIRST_LINES.map((b) => b.gutenbergId));
/** Books on the front shelf use sharp covers kept with the site. */
export const coverOf = (book) => (OURS.has(book.gutenbergId) ? `/covers/${book.gutenbergId}.webp` : book.coverUrl);

export const firstLineOf = (book) => FIRST_LINES.find((b) => b.gutenbergId === book?.gutenbergId)?.line;

/** Same colours and objects as the app's Search screen. */
const LOOK = {
  Fiction: ['#4B2FE0', '#fff', 'notebook'], Science: ['#FFC145', '#14112B', 'lab'], History: ['#FF6A3D', '#14112B', 'clock'],
  Business: ['#12B5A5', '#14112B', 'money'], Philosophy: ['#7B5CFF', '#fff', 'bulb'], Technology: ['#4B2FE0', '#fff', 'computer'],
  Arts: ['#FFC145', '#14112B', 'palette'], Health: ['#FF6A3D', '#14112B', 'heart'], Law: ['#12B5A5', '#14112B', 'shield'],
  Education: ['#7B5CFF', '#fff', 'target'],
};
export function topicLook(topic = '') {
  const [color, ink, art] = LOOK[topic] ?? LOOK[Object.keys(LOOK).find((t) => topic.includes(t))] ?? ['#7B5CFF', '#fff', 'explorer'];
  return { color, ink, art };
}

const SPINES = [['#1E0F73', '#fff'], ['#FF6A3D', '#14112B'], ['#FFC145', '#14112B'], ['#12B5A5', '#14112B'], ['#14112B', '#fff'], ['#FFE6DC', '#14112B'], ['#EDE8FF', '#1E0F73']];
export const spineOf = (i) => SPINES[i % SPINES.length];

/** How far item i is from the one in front, going the short way round a circular shelf. */
export function offsetFrom(i, at, count) {
  const o = (((i - at) % count) + count) % count;
  return o > count / 2 ? o - count : o;
}

/** The newest real episode leads: not a trailer, not an advert. */
export const freshest = (shows) => shows.filter((s) => s.episodes?.length)
  .map((show) => ({ show, episode: show.episodes.find((e) => !e.duration || e.duration >= 300) ?? show.episodes[0] }))
  .sort((a, b) => (b.episode.publishDate ?? '').localeCompare(a.episode.publishDate ?? ''));

export const secure = (url) => url?.replace(/^http:/, 'https:');
