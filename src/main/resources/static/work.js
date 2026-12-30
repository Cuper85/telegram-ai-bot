'use strict';
// Minute ranges use a closed start and an open end. Also used by the offline adapter.
window.workDay = (person, date, rules) => {
  const relevant = rules.filter((r) => r.staff === person?.name && r.first <= date && date <= r.last);
  const closed = relevant.find((r) => ['SICK', 'VACATION', 'OFF'].includes(r.kind));
  const custom = relevant.find((r) => r.kind === 'SHIFT');
  const week = person?.week?.[(new Date(date + 'T12:00').getDay() + 6) % 7];
  const shift =
    !person?.active || closed ? '-' : custom ? custom.start.slice(0, 5) + '-' + custom.end.slice(0, 5) : week;
  const minutes = (t) => +t.slice(0, 2) * 60 + +t.slice(3, 5);
  const breaks = relevant
    .filter((r) => ['LUNCH', 'BUFFER'].includes(r.kind))
    .map((r) => ({ from: minutes(r.start), to: minutes(r.end), kind: r.kind }))
    .sort((a, b) => a.from - b.from);
  const free = [];
  if (shift && shift !== '-') {
    let [cursor, stop] = shift.split('-').map(minutes);
    for (const b of breaks) {
      if (b.to <= cursor || b.from >= stop) continue;
      if (cursor < b.from) free.push([cursor, b.from]);
      cursor = b.to;
    }
    if (cursor < stop) free.push([cursor, stop]);
  }
  return {
    shift,
    breaks,
    free,
    closed: closed?.kind,
    fits: (start, length) => free.some(([a, b]) => a <= start && start + length <= b),
  };
};
