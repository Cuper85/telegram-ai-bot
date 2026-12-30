'use strict';
// Use the studio's ISO date and settled amounts. Group moved visits by the original billing account.
window.clientMetrics = (db) => {
  const days = (a, b) => (Date.parse(a) - Date.parse(b)) / 86400000;
  const value = new Map();
  const people = new Map(db.clients.map((c) => [c.id, { c, rows: [], total: 0, points: 0, upcoming: false }]));
  for (const p of db.payments) value.set(p.account, (value.get(p.account) || 0) + p.amount);
  for (const v of db.visits) {
    const person = people.get(v.clientId);
    if (!person) continue;
    const net = value.get(v.account || v.id) || 0;
    const confirmed = v.status === 'CONFIRMED';
    const earned = confirmed && v.attended ? Math.floor((net * (v.rewardRate || 0)) / 100) : 0;
    const spent = confirmed ? v.redeemed || 0 : 0;
    person.points += earned - spent;
    person.rows.push({ v, net, earned, spent });
    const end = new Date(v.date + 'T' + v.time + 'Z').getTime() + v.minutes * 60000;
    if ((confirmed || v.status === 'WAITING_CONFIRMATION') && end > Date.parse(db.today + 'T' + db.now + 'Z'))
      person.upcoming = true;
  }
  const today = db.today.slice(5);
  for (const p of people.values()) {
    p.rows.sort((a, b) => (b.v.date + b.v.time).localeCompare(a.v.date + a.v.time));
    p.completed = p.rows.filter((r) => r.v.attended && r.v.status === 'CONFIRMED');
    p.count = p.completed.length;
    p.total = p.completed.reduce((n, r) => n + r.net, 0);
    p.average = p.count ? Math.round(p.total / p.count) : null;
    p.last = p.completed[0]?.v.date;
    p.ago = p.count ? days(db.today, p.last) : null;
    p.gap = p.count > 1 ? Math.round(days(p.last, p.completed.at(-1).v.date) / (p.count - 1)) : null;
    p.segment = !p.count
      ? 'new'
      : p.ago >= db.crm.inactive && !p.upcoming
        ? 'lost'
        : p.count >= 3
          ? 'regular'
          : 'recent';
    p.birthday =
      p.c.birthday === today ||
      (p.c.birthday === '02-29' && today === '02-28' && new Date(+db.today.slice(0, 4), 2, 0).getDate() === 28);
  }
  return people;
};
