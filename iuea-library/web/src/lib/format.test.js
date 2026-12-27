import assert from 'node:assert/strict';
import test from 'node:test';
import { axisTicks, errorText, fillDays, weekGrid } from './format.js';

test('days without readers show as zero, across a new year', () => {
  const days = fillDays([{ date: '12/31', count: 4 }], 3, new Date('2027-01-01T01:00:00Z'));
  assert.deepEqual(days, [{ label: '30 Dec', count: 0 }, { label: '31 Dec', count: 4 }, { label: '1 Jan', count: 0 }]);
});

test('Saturday 23:00 UTC is Sunday 02:00 in Kampala', () => {
  const grid = weekGrid([{ day: 6, hour: 23, count: 5 }], 180);
  assert.equal(grid[6][2], 5);
  assert.equal(weekGrid([{ day: 0, hour: 1, count: 2 }], -300)[5][20], 2);
});

test('axis steps are round and always reach the top', () => {
  assert.deepEqual(axisTicks(0), [0, 1, 2, 3, 4]);
  assert.deepEqual(axisTicks(44), [0, 20, 40, 60]);
  assert.deepEqual(axisTicks(2000), [0, 500, 1000, 1500, 2000]);
});

test('the field problem wins over the general message', () => {
  const err = { response: { data: { message: 'Validation failed.', errors: { title: ['title is required.'] } } } };
  assert.equal(errorText(err, 'x'), 'title is required.');
  assert.equal(errorText(new Error('offline'), 'Try again'), 'Try again');
});
