import test from 'node:test';
import assert from 'node:assert/strict';

globalThis.window = globalThis;
await import('../src/main/resources/static/team.js');

const dates = ['2026-01-01', '2026-01-02'];
const staff = [{ name: 'Анна' }, { name: 'Мария' }, { name: 'Ева' }];
const sale = { staff: 'Анна', date: dates[0], time: '11:00', attended: true, net: 800, payout: 500, rating: 5 };

test('Report uses completed visits only, excludes voids and other periods and counts losses', () => {
  const r = teamReport(
    {
      lines: [sale, { ...sale, attended: null }, { ...sale, attended: false }, { ...sale, date: '2026-01-03' }],
      expenses: [
        { incurred: dates[1], amount: 420 },
        { incurred: dates[1], amount: 11, voided: true },
        { incurred: '2025-12-31', amount: 50 },
      ],
    },
    staff,
    dates,
  );
  assert.deepEqual([r.done.length, r.net, r.payroll, r.out, r.profit], [1, 800, 500, 420, -120]);
  assert.equal(r.groups[0].count, 1);
  assert.equal(r.groups[1].rating, null);
});

test('Missing terms hide profit and individual total. Explicit zero is a valid rate', () => {
  const r = teamReport({ lines: [sale, { ...sale, payout: null }] }, staff, dates);
  assert.equal(r.profit, null);
  assert.equal(r.groups[0].payout, null);
  assert.equal(r.missing, 1);
  assert.equal(teamReport({ lines: [{ ...sale, payout: 0 }] }, staff, dates).profit, 800);
  assert.equal(teamReport({ lines: [] }, staff, dates).profit, 0);
});

test('Rank by unrounded average, then review count. Unrated visits do not lower the score', () => {
  const r = teamReport(
    {
      lines: [
        sale,
        { ...sale, staff: 'Мария' },
        { ...sale, staff: 'Мария' },
        { ...sale, rating: null },
        { ...sale, staff: 'Ева', rating: 4 },
        { ...sale, staff: 'Ева', rating: 5 },
      ],
    },
    staff,
    dates,
  );
  assert.deepEqual(
    r.groups.map((g) => [g.name, g.rating, g.count]),
    [
      ['Мария', 5, 2],
      ['Анна', 5, 1],
      ['Ева', 4.5, 2],
    ],
  );
});
