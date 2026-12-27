import test from 'node:test';
import assert from 'node:assert/strict';
import { FIRST_LINES, freshest, offsetFrom, topicLook } from './shelf.js';

test('the shelf goes round the short way', () => {
  assert.equal(offsetFrom(0, 16, 17), 1);
  assert.equal(offsetFrom(16, 0, 17), -1);
  assert.equal(offsetFrom(3, 3 + 17 * 4, 17), 0);
});

test('every book on the front shelf is complete and appears once', () => {
  assert.equal(new Set(FIRST_LINES.map((b) => b.id)).size, FIRST_LINES.length);
  assert.ok(FIRST_LINES.every((b) => b.title && b.author && b.line.length < 150));
  assert.equal(topicLook('Computer Science').art, 'lab');
  assert.equal(topicLook('General').art, 'explorer');
});

test('the newest full episode leads, not an advert', () => {
  const show = (id, ...episodes) => ({ id, episodes });
  const [first] = freshest([show('old', { duration: 900, publishDate: '2020' }), show('empty'), show('new', { duration: 60, publishDate: '2026-12' }, { duration: 1800, publishDate: '2026-11' })]);
  assert.deepEqual([first.show.id, first.episode.duration], ['new', 1800]);
});
