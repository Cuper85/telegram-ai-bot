'use strict';
(() => {
  const $ = (s) => document.querySelector(s);
  const main = $('#main'),
    sidebar = $('#sidebar'),
    dialog = $('#sheet');
  const demo = window.lunaDemo;
  const nav = {
    calendar: 'Календарь',
    inbox: 'Заявки',
    clients: 'Клиенты',
    team: 'Мастера',
    service: 'Услуги',
    chart: 'Аналитика',
    ai: 'ИИ-ассистент',
  };
  const modes = { day: 'День', week: 'Неделя', month: 'Месяц' };
  const icons = {
    calendar: 'M6 5H4Q2 5 2 7V19Q2 21 4 21H20Q22 21 22 19V7Q22 5 20 5H18M8 5H16M7 3V7M17 3V7M2 10H22M7 15h2m4 0h2',
    inbox: 'M3 13l3-9h12l3 9v7H3zM3 13h5l2 3h4l2-3h5',
    clients: 'M15 21v-2a5 5 0 0 0-5-5H7a5 5 0 0 0-5 5v2M8.5 3a4 4 0 1 0 .01 0M16 3a4 4 0 0 1 0 8m1 3q5 1 5 7',
    team: 'M12 12a4.5 4.5 0 1 0-.01 0M3 21q0-6 9-6m2 4 2.5 2.5L22 15',
    service: 'M4 4a3.5 3.5 0 1 0 .01 0m0 10a3.5 3.5 0 1 0 .01 0M7 9l14 12M7 15 21 3',
    chart: 'M4 4v16h17M9 15v-4m5 4V5m5 10V8',
    ai: 'M11 3c1.6 7 2 8 9 9-7 1.5-7.5 2-9 10-1.5-8-2-8.5-9-10 7-1 7.4-2 9-9ZM19 2v6M16 5h6',
    plus: 'M5 12h14M12 5v14',
    prev: 'm14 6-6 6 6 6',
    next: 'm10 6 6 6-6 6',
    down: 'm6 9 6 6 6-6',
    close: 'm5 5 14 14M19 5 5 19',
    check: 'm5 12 4 4L19 6',
    menu: 'M3 5h18M3 12h18M3 19h18',
    clock: 'M12 2a10 10 0 1 0 .01 0M12 7v5l3 2',
    logout: 'M9 3H4v18h5m7-14 5 5-5 5m5-5H8',
    bell: 'M5 10a7 7 0 1 1 14 0q0 5 2 7H3q2-2 2-7M10 20q2 3 4 0',
    search: 'M10.5 3a7.5 7.5 0 1 0 .01 0M16 16l5 5',
    arrow: 'M6 18 18 6M7 6h11v11',
    rub: 'M8 21V4h6a4.5 4.5 0 0 1 0 9H5m0 4h10',
    load: 'M12 3a9 9 0 1 0 9 9h-9ZM15 2v7h7q-1-6-7-7Z',
    studio:
      'M4 11v10h16V11M2 8l3-5h14l3 5a3.36 3.36 0 0 1-6.66 1 3.36 3.36 0 0 1-6.68 0A3.36 3.36 0 0 1 2 8ZM9 21v-6h6v6',
    refresh: 'M21 4v6h-6M3 20v-6h6M21 10a9.2 9.2 0 0 0-17-3M3 14a9.2 9.2 0 0 0 17 3',
  };
  const icon = (name, size = 19) =>
    `<svg width="${size}" height="${size}" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.7"><path d="${icons[name]}"/></svg>`;
  const esc = (s) =>
    String(s ?? '').replace(
      /[&<>"']/g,
      (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c],
    );
  const btn = (act, content, cls = '', value = '', title = '') =>
    `<button type="button" class="${cls}" data-act="${act}" data-id="${esc(value)}" ${title ? `title="${esc(title)}" aria-label="${esc(title)}"` : ''}>${content}</button>`;
  const op = (value, text, selected) =>
    `<option value="${esc(value)}" ${selected ? 'selected' : ''}>${esc(text)}</option>`;
  const days = ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'];
  const range = (n) => Array.from({ length: n }, (_, i) => i);
  const pad = (n) => String(n).padStart(2, '0');
  const date = (d) => new Date(d + 'T12:00:00');
  const key = (d) => [d.getFullYear(), pad(d.getMonth() + 1), pad(d.getDate())].join('-');
  const add = (d, n) => {
    const a = date(d);
    a.setDate(a.getDate() + n);
    return key(a);
  };
  const weekday = (d) => (date(d).getDay() + 6) % 7;
  const fmt = (d, opts = { day: 'numeric', month: 'long' }) =>
    date(d).toLocaleDateString('ru-RU', opts).replace(/ г\.$/, '');
  const cap = (s) => s[0].toUpperCase() + s.slice(1);
  const minutes = (t) => +t.slice(0, 2) * 60 + +t.slice(3, 5);
  const time = (n) => pad(Math.floor(n / 60)) + ':' + pad(n % 60);
  const end = (v) => time(minutes(v.time) + v.minutes);
  const rub = (n) => (n == null ? 'Цена не указана' : n.toLocaleString('ru') + ' ₽');
  const quote = (v) => (v.startingAt ? 'от ' : '') + rub(v.price);
  const confirmed = (v) => v.status === 'CONFIRMED';
  const waiting = (v) => v.status === 'WAITING_CONFIRMATION';
  const live = (v) => confirmed(v) || waiting(v);
  const order = (a, b) => (a.date + a.time).localeCompare(b.date + b.time);
  const future = (v) => v.date + v.time > db.today + db.now;
  const visitById = (id) => db.visits.find((v) => v.id == id);
  const staffByName = (name) => db.staff.find((p) => p.name === name);
  const shift = (p, d) => (p?.active ? p.week[weekday(d)] : '-');
  const initials = (name) =>
    name
      .split(/\s+/)
      .slice(0, 2)
      .map((a) => a[0])
      .join('')
      .toUpperCase();
  const avatar = (name, i = 0) => `<span class="avatar c${i % 5}">${esc(initials(name))}</span>`;
  const empty = (text) => `<p class="empty">${esc(text)}</p>`;
  const pending = () => db.visits.filter(waiting).sort(order);
  let db,
    token,
    day,
    page = 'calendar',
    mode = 'day',
    filter = '',
    query = '',
    saving = false,
    timer,
    generation = 0;
  function toast(text) {
    clearTimeout(timer);
    $('#toast').textContent = text;
    $('#toast').classList.add('show');
    timer = setTimeout(() => $('#toast').classList.remove('show'), 3800);
  }
  async function request(path, body) {
    const response = await fetch(
      path,
      body
        ? {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': token },
            body: JSON.stringify(body),
          }
        : { cache: 'no-store' },
    );
    if ([401, 403].includes(response.status)) {
      location.replace('/signin.html');
      throw Error('Войдите заново.');
    }
    if (!response.ok)
      throw Error((await response.json().catch(() => ({}))).error || 'Проверьте данные и обновите страницу.');
    return response;
  }
  async function refresh(quiet = false) {
    const serial = ++generation;
    try {
      const next = demo ? demo.get() : await (await request('/api/state')).json();
      if (serial !== generation || (quiet && (dialog.open || saving || page === 'ai'))) return;
      db = next;
      day ||= db.today;
      render();
    } catch (e) {
      if (!db) main.innerHTML = empty('Нет связи со студией') + btn('retry', 'Повторить', 'primary');
      toast('Не удалось обновить данные. Проверьте подключение.');
    }
  }
  function period() {
    if (mode === 'day') return [day];
    if (mode === 'week') return range(7).map((i) => add(day, i - weekday(day)));
    const first = day.slice(0, 8) + '01';
    return range(new Date(+day.slice(0, 4), +day.slice(5, 7), 0).getDate()).map((i) => add(first, i));
  }
  function navigate(n) {
    if (mode === 'month') {
      const d = date(day);
      d.setDate(1);
      d.setMonth(d.getMonth() + n);
      day = key(d);
    } else day = add(day, (mode === 'week' ? 7 : 1) * n);
    render();
  }
  function header() {
    const count = pending().length;
    sidebar.innerHTML = `<div class="logo"><img src="mark.svg" alt="">Luna <em>AI</em></div>
    <div class="studio">${icon('studio')}<strong>${esc(db.settings.title)}</strong></div>
    <nav>${Object.entries(nav)
      .map(
        ([id, name], i) =>
          (i === 0 ? '<h6>Рабочее место</h6>' : i === 3 ? '<h6>Управление</h6>' : '') +
          btn(
            'nav',
            icon(id) + name + (id === 'inbox' && count ? `<b class="badge">${count}</b>` : ''),
            page === id ? 'selected' : '',
            id,
          ),
      )
      .join('')}</nav>
    <div class="spacer"></div>
    ${btn('nav', `<div class="glow">${icon('ai', 22)}</div><div><strong>Luna AI</strong><small class="status ${db.settings.assistant && db.keyConfigured ? 'on' : ''}">${db.settings.assistant && db.keyConfigured ? 'Ассистент активен' : db.settings.assistant ? 'Нужен ключ ИИ' : 'ИИ выключен'}</small></div>${icon('arrow', 16)}`, 'botCard', 'ai')}
    <div class="owner">${avatar('Администратор', 3)}<div><strong>Администратор</strong><small>${demo ? 'Демо-режим' : 'Владелец'}</small></div>${demo ? btn('reset', icon('refresh'), 'round', '', 'Сбросить демо') : btn('logout', icon('logout'), 'round', '', 'Выйти')}</div>`;
    const actions = {
      calendar: ['new', 'Новая запись'],
      team: ['staff', 'Добавить мастера'],
      service: ['service', 'Добавить услугу'],
    };
    const act = actions[page];
    main.innerHTML = `<header>${btn('menu', icon('menu', 23), 'round burger', '', 'Меню')}<img class="mobileMark" src="mark.svg" alt="Luna AI"><h1>${nav[page]}</h1>
    <div class="headerRight"><span class="zone" title="Время студии">${icon('clock', 16)}${esc(db.now)} · ${esc(db.zone === 'Europe/Moscow' ? 'Москва' : db.zone)}</span>
    ${btn('nav', icon('bell', 20) + (count ? '<i></i>' : ''), 'round alert', 'inbox', 'Заявки')}
    ${act ? btn(act[0], icon('plus') + `<span>${act[1]}</span>`, 'primary add', '', act[1]) : ''}</div></header>
    <section id="body"></section>`;
  }
  function toolbar(list) {
    const title =
      mode === 'day'
        ? fmt(day, { day: 'numeric', month: 'long', year: 'numeric' })
        : mode === 'week'
          ? fmt(list[0]) + ' – ' + fmt(list.at(-1), { day: 'numeric', month: 'short', year: 'numeric' })
          : cap(fmt(day, { month: 'long', year: 'numeric' }));
    return `<div class="toolbar"><div class="row dateRow">
    <div class="arrows">${btn('prev', icon('prev', 17), 'round', '', 'Назад')}${btn('next', icon('next', 17), 'round', '', 'Вперёд')}</div>
    <h2>${title}</h2>${btn('today', 'Сегодня', 'soft')}</div>
    <div class="row options"><div class="select">${icon('clients', 16)}<select id="filter" aria-label="Мастер">${op('', 'Все мастера', !filter)}${db.staff.map((p) => op(p.name, p.name, p.name === filter)).join('')}</select>${icon('down', 14)}</div>
    <div class="seg">${Object.entries(modes)
      .map(([id, t]) => btn('mode', t, mode === id ? 'active' : '', id))
      .join('')}</div></div></div>`;
  }
  function dataFor(list) {
    const dates = new Set(list);
    const visits = db.visits.filter((v) => dates.has(v.date) && (!filter || v.staff === filter));
    const rows = visits.filter(confirmed);
    const people = db.staff.filter((p) =>
      filter ? p.name === filter : p.active || visits.some((v) => live(v) && v.staff === p.name),
    );
    const load = people.map((p) => {
      const available = list.reduce((sum, d) => {
        const interval = shift(p, d);
        if (interval === '-') return sum;
        const [a, b] = interval.split('-');
        return sum + minutes(b) - minutes(a);
      }, 0);
      const own = rows.filter((v) => v.staff === p.name);
      const used = own.reduce((s, v) => s + v.minutes, 0);
      return {
        p,
        used,
        available,
        count: own.length,
        percent: available ? Math.round((used / available) * 100) : null,
      };
    });
    const total = (name) => load.reduce((sum, o) => sum + o[name], 0);
    const value = rows.reduce((n, r) => n + (r.price || 0), 0);
    const values = [
      visits.filter(live).length,
      visits.filter(waiting).length,
      value,
      total('available') ? Math.round((100 * total('used')) / total('available')) : null,
    ];
    return { visits, rows, load, people, values };
  }
  function spark(values, i) {
    const max = Math.max(1, ...values);
    const pts = values.map((v, j) => [j * 14, 32 - (28 * v) / max]);
    let line = 'M' + pts[0];
    for (let j = 1; j < pts.length; j++) {
      const [x, y] = pts[j],
        prev = pts[j - 1];
      line += ` C${x - 7},${prev[1]} ${x - 7},${y} ${x},${y}`;
    }
    return `<svg class="spark" viewBox="-2 0 90 40" role="img"><title>По дням за 7 дней до конца периода · ${values.join(' · ')}</title>
    <defs><linearGradient id="g${i}" x2="0" y2="1"><stop stop-color="currentColor" stop-opacity=".34"/><stop offset="1" stop-color="currentColor" stop-opacity="0"/></linearGradient></defs>
    <path d="${line} L84 40H0Z" fill="url(#g${i})"/><path d="${line}" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>`;
  }
  function stats(list, values) {
    const history = range(7).map((i) => dataFor([add(list.at(-1), i - 6)]).values);
    return `<div class="stats">${['Всего записей', 'Ждут ответа', 'План по выручке', 'Загрузка']
      .map(
        (label, i) => `<div class="stat c${[0, 4, 2, 1][i]}">
    <div>${icon(['calendar', 'clock', 'rub', 'load'][i], 17)}${label}</div>
    <b class="${i === 2 && values[2] >= 100000 ? 'longValue' : ''}">${[values[0], values[1], rub(values[2]), values[3] == null ? '—' : values[3] + '%'][i]}</b>${spark(
      history.map((a) => a[i] || 0),
      i,
    )}</div>`,
      )
      .join('')}</div>`;
  }

  function card(v, i, total) {
    const top = (minutes(v.time) - 600) / 60,
      height = v.minutes / 60;
    const title = `${v.time}–${end(v)} · ${v.name} · ${v.service} · ${status(v)}`;
    return `<button type="button" class="event ${waiting(v) ? 'pending' : ''} ${height < 0.8 ? 'compact' : ''}" title="${esc(title)}" data-act="visit" data-id="${v.id}"
    style="top:calc(var(--hour)*${top} + 3px);height:max(23px,calc(var(--hour)*${height} - 6px));left:calc(${(100 * i) / total}% + 5px);width:calc(${100 / total}% - 10px)">
    <span class="eventTime">${v.time} – ${end(v)} ${waiting(v) ? icon('clock', 15) : icon('check', 16)}</span>
    <strong>${esc(v.name)}</strong><span>${esc(v.service)}</span>
    ${height >= 1.45 ? `<small>${waiting(v) ? 'Ожидает ответа' : quote(v)}</small>` : ''}</button>`;
  }
  function track(events) {
    // Partition overlapping requests into lanes. A pending request doesn't reserve a slot.
    let result = '',
      group = [],
      until = 0;
    function flush() {
      const lanes = [];
      const positions = group.map((v) => {
        let lane = lanes.findIndex((t) => t <= v.time);
        if (lane < 0) lane = lanes.length;
        lanes[lane] = end(v);
        return lane;
      });
      result += group.map((v, i) => card(v, positions[i], lanes.length)).join('');
      group = [];
    }
    for (const v of events.sort(order)) {
      if (minutes(v.time) >= until) flush();
      until = Math.max(until, minutes(end(v)));
      group.push(v);
    }
    flush();
    return result;
  }
  function timeline({ visits, people }) {
    const events = visits.filter(live);
    const columns = [...people];
    if (events.some((v) => !staffByName(v.staff))) columns.push({ name: 'Без мастера', unknown: true });
    if (!columns.length) return empty('Добавьте активного мастера в разделе «Мастера».');
    const shortest = events.reduce((n, v) => Math.min(n, v.minutes), 20);
    const scale = shortest < 20 ? ';--hour:' + Math.ceil(1740 / shortest) + 'px' : '';
    const current = minutes(db.now) - 600;
    const isNow = day === db.today && current >= 0 && current < 660;
    return `<div class="board"><div class="timeline" style="--count:${columns.length}${scale}">
    <div class="rail"><div class="head">${icon('clock', 17)}</div><div class="hours">${range(12)
      .map((i) => `<time style="top:calc(var(--hour)*${i})">${10 + i}:00</time>`)
      .join('')}</div></div>
    ${columns
      .map((p) => {
        const list = events.filter((v) => (p.unknown ? !staffByName(v.staff) : v.staff === p.name));
        const index = Math.max(0, db.staff.indexOf(p));
        const work = shift(p, day);
        const [start, stop] = work === '-' ? [600, 600] : work.split('-').map(minutes);
        return `<div class="lane c${index % 5}"><div class="head">${avatar(p.name, index)}
        <div><strong>${esc(p.name)}</strong><small>${p.unknown ? 'Нужно назначить' : work === '-' ? 'Выходной' : work.replace('-', ' – ')}</small></div>
        <span class="counter">${list.length}</span></div>
        <div class="hours">${!p.unknown ? `<div class="off" style="height:calc(var(--hour)*${(start - 600) / 60})"></div><div class="off" style="bottom:0;height:calc(var(--hour)*${(1260 - stop) / 60})"></div>` : ''}
        ${!p.unknown && work !== '-' && day >= db.today ? `<button type="button" tabindex="-1" aria-label="Добавить запись" class="slot" data-act="slot" data-id="${esc(p.name)}" style="top:calc(var(--hour)*${(start - 600) / 60});height:calc(var(--hour)*${(stop - start) / 60})"></button>` : ''}
        ${track(list)}</div></div>`;
      })
      .join('')}
    ${isNow ? `<div class="now" style="top:calc(var(--head) + var(--hour)*${current / 60})"><b>${db.now}</b></div>` : ''}</div></div>`;
  }
  function grid(list, data) {
    const monthly = mode === 'month';
    const first = monthly ? weekday(list[0]) : 0;
    const cells = range(Math.ceil((list.length + first) / 7) * 7).map((i) => add(list[0], i - first));
    return `<div class="board"><div class="period ${mode}">${days.map((d) => `<div class="dow">${d}</div>`).join('')}
    ${cells
      .map((d) => {
        const vs = data.visits.filter((v) => v.date === d && live(v)).sort(order);
        const limit = monthly ? 3 : vs.length;
        return `<div class="dateCell ${!list.includes(d) ? 'dim' : ''} ${db.today === d ? 'today' : ''}">
        ${btn('day', `<b>${+d.slice(-2)}</b>${vs.length ? `<span>${vs.length}</span>` : ''}`, 'dayLink', d, fmt(d))}
        ${vs
          .slice(0, limit)
          .map((v) =>
            btn(
              'visit',
              `<b>${v.time}</b> ${esc(v.name)}${!monthly ? `<small>${esc(v.staff || 'Любой мастер')}</small>` : ''}`,
              'chip c' + (waiting(v) ? 4 : Math.max(0, db.staff.indexOf(staffByName(v.staff))) % 5),
              v.id,
              v.service,
            ),
          )
          .join('')}
        ${vs.length > limit ? btn('day', 'Ещё ' + (vs.length - limit), 'more', d) : ''}</div>`;
      })
      .join('')}</div></div>`;
  }
  function analytics(data) {
    const bars = data.load
      .map(
        (
          { p, count, used, available, percent },
          i,
        ) => `<div class="meter c${i % 5}"><div class="row">${avatar(p.name, i)}
    <div class="grow"><strong>${esc(p.name)}</strong><small>Визитов · ${count} &nbsp; ${used} из ${available} мин</small></div>
    <b>${percent == null ? '—' : percent + '%'}</b></div><div><i style="width:${Math.min(100, percent || 0)}%"></i></div></div>`,
      )
      .join('');
    const grouped = new Map();
    for (const row of data.rows) {
      const item = grouped.get(row.service) || { count: 0, value: 0 };
      item.count++;
      item.value += row.price || 0;
      grouped.set(row.service, item);
    }
    return `<div class="cards analytics"><div class="panel stack"><h2>Загрузка мастеров</h2>${bars || empty('Нет мастеров')}
    <p>Время подтверждённых визитов относительно текущего графика смен. Для прошлых дней используется тот же график.</p></div>
    <div class="panel stack"><h2>План по услугам</h2>${
      [...grouped]
        .sort((a, b) => b[1].value - a[1].value)
        .map(
          ([name, item]) =>
            `<div class="row line"><div class="grow">${esc(name)}<small>Визитов · ${item.count}</small></div><strong>${rub(item.value)}</strong></div>`,
        )
        .join('') || empty('Нет подтверждённых записей')
    }
    <p>Сумма по подтверждённым визитам до скидок и доплат. Оплата не отслеживается. Старые записи без цены не входят в сумму.</p></div></div>`;
  }
  function calendar() {
    const list = period(),
      data = dataFor(list);
    return (
      stats(list, data.values) +
      toolbar(list) +
      (page === 'chart' ? analytics(data) : mode === 'day' ? timeline(data) : grid(list, data)) +
      (page === 'calendar'
        ? '<div class="legend"><span>Подтверждено</span><span>Ждёт ответа</span><span>Вне смены</span></div>'
        : '')
    );
  }
  function status(v) {
    return waiting(v)
      ? v.originalId
        ? 'Запрос переноса'
        : 'Ждёт ответа'
      : confirmed(v)
        ? 'Подтверждено'
        : v.replacedBy
          ? 'Перенесено'
          : v.status === 'NEW'
            ? 'Новая'
            : 'Отменено';
  }
  function visitRow(v) {
    return btn(
      'visit',
      `<div><strong>${fmt(v.date)} · ${v.time}</strong><small>№ ${v.id}</small></div>
    <div class="grow"><strong>${esc(v.name)}</strong><small>${esc(v.service)} · ${esc(v.staff || 'Любой мастер')}</small></div>
    <span class="tag ${waiting(v) ? 'c4' : confirmed(v) ? 'c2' : 'neutral'}">${status(v)}</span>${icon('next', 16)}`,
      'listRow',
      v.id,
    );
  }
  function clients() {
    const list = db.clients.filter((c) =>
      [c.name, c.phone, String(c.phone).replace(/\D/g, '')]
        .join(' ')
        .toLowerCase()
        .includes(query.trim().toLowerCase()),
    );
    return (
      list
        .map((c, i) => {
          const rows = db.visits.filter((v) => v.clientId === c.id && confirmed(v)).sort(order);
          const next = rows.find(future);
          return btn(
            'client',
            `${avatar(c.name, i)}<div class="grow"><strong>${esc(c.name)}</strong><small>${esc(c.phone || 'Телефон не указан')}</small></div>
      <div class="secondary">${next ? fmt(next.date) + ' · ' + next.time : '—'}<small>Ближайший визит</small></div>
      <div>${rows.length}<small>Визиты</small></div>${icon('next', 16)}`,
            'listRow',
            c.id,
          );
        })
        .join('') || empty(query ? 'Клиенты не найдены' : 'Здесь появятся клиенты, которые напишут боту.')
    );
  }
  function team() {
    return `<div class="cards">${db.staff
      .map((p, i) =>
        btn(
          'staff',
          `<div class="row">${avatar(p.name, i)}
    <div class="grow"><h3>${esc(p.name)}</h3><small>${p.active ? 'Активен' : 'Скрыт из записи'}</small></div>${icon('arrow')}</div>
    <div class="weekdays c${i % 5}">${p.week.map((w, j) => `<span class="${p.active && w !== '-' ? 'working' : ''}" title="${w}">${days[j]}</span>`).join('')}</div>
    <small>Услуг · ${db.services.filter((s) => s.active && s.staff.includes(p.name)).length} &nbsp; Сегодня · ${shift(p, db.today) === '-' ? 'Выходной' : shift(p, db.today)}</small>`,
          'panel stack',
          p.name,
        ),
      )
      .join('')}</div>`;
  }
  function services() {
    return `<div class="panel list">${
      db.services
        .map((s, i) =>
          btn(
            'service',
            `<span class="avatar c${i % 5}">${icon('service')}</span><div class="grow">
    <strong>${esc(s.name)} ${!s.active ? '· В архиве' : ''}</strong><small>${s.minutes} мин · ${esc(s.staff.join(', ') || 'Нет мастеров')}</small></div>
    <strong>${s.startingAt ? 'от ' : ''}${rub(s.price)}</strong>${icon('next', 16)}`,
            'listRow',
            s.id,
          ),
        )
        .join('') || empty('Добавьте первую услугу.')
    }</div>`;
  }
  const field = (label, id, value, type = 'text', extra = '') =>
    `<label>${label}<input name="${id}" type="${type}" value="${esc(value)}" required ${extra}></label>`;
  const select = (label, id, options) =>
    `<label>${label}<select name="${id}" required>${options}</select></label>`;
  const check = (label, name, checked, value = '1') =>
    `<label class="check"><input type="checkbox" name="${name}" value="${esc(value)}" ${checked ? 'checked' : ''}><span>${esc(label)}</span></label>`;
  const submit = (label = 'Сохранить') =>
    `<div role="alert" class="error"></div><button type="submit" class="primary">${label}</button>`;
  function ai() {
    const s = db.settings;
    return `<div class="cards ai"><form data-form="settings" class="panel stack">
    <h2>Профиль студии</h2>${field('Название', 'title', s.title, 'text', 'maxlength="70"')}
    ${check('Отвечать на вопросы с помощью ИИ', 'assistant', s.assistant)}
    ${!db.keyConfigured ? '<p class="error">Для ответов ИИ настрой GEMINI_API_KEY на сервере.</p>' : ''}
    ${field('Стиль общения', 'tone', s.tone, 'text', 'maxlength="80"')}
    <label>Приветствие при /start<textarea name="greeting" maxlength="500" rows="4" required>${esc(s.greeting)}</textarea></label>
    <label>Информация для ответов<textarea name="information" maxlength="2000" rows="5" required>${esc(s.information)}</textarea></label>
    ${submit('Сохранить настройки')}</form>
    <div class="panel stack preview"><div class="logo"><img src="mark.svg" alt="">Luna <em>AI</em></div><h3>Первое сообщение</h3>
    <div id="bubble">${esc(s.greeting)}</div><p>В приветствии можно рассказать, как записаться. В информации для ответов укажи адрес, правила посещения и часы работы. Цены берутся из раздела «Услуги».</p>
    <p>Бот принимает заявки и без ИИ. Для генерации ответов текст вопроса и информация о студии передаются в Gemini. Не указывай здесь пароли и данные клиентов.</p></div></div>`;
  }
  function render() {
    const scroll = $('.board')?.scrollLeft || 0;
    header();
    const pages = {
      calendar,
      chart: calendar,
      team,
      service: services,
      ai,
      inbox: () =>
        `<div class="panel list">${pending().map(visitRow).join('') || empty('Все заявки обработаны')}</div>`,
      clients: () =>
        `<div class="search">${icon('search')}<input type="search" id="search" aria-label="Найти клиента" placeholder="Поиск по имени или телефону" value="${esc(query)}"></div><div class="panel list" id="clients">${clients()}</div>`,
    };
    $('#body').innerHTML = pages[page]();
    if ($('.board')) $('.board').scrollLeft = scroll;
    document.title = nav[page] + ' · Luna AI';
  }

  function openSheet(title, content) {
    dialog.innerHTML = `<div class="toolbar"><h2 id="dialogTitle">${esc(title)}</h2>${btn('close', icon('close'), 'round', '', 'Закрыть')}</div>${content}`;
    if (!dialog.open) dialog.showModal();
    dialog.scrollTop = 0;
  }
  function visit(v) {
    const active = waiting(v)
      ? (future(v) ? btn('confirm', 'Подтвердить', 'primary', v.id) : '<p>Время уже прошло.</p>') +
        btn('reject', 'Отклонить', 'danger', v.id)
      : confirmed(v) && future(v)
        ? btn('move', 'Перенести запись', 'primary', v.id) + btn('cancel', 'Отменить запись', 'danger', v.id)
        : '';
    openSheet(
      'Запись № ' + v.id,
      `<div class="stack"><span class="tag ${waiting(v) ? 'c4' : confirmed(v) ? 'c2' : 'neutral'}">${status(v)}</span>
    <div class="row">${avatar(v.name)}<div class="grow"><h3>${esc(v.name)}</h3><small>${esc(v.phone)}</small></div>${btn('client', 'История', 'soft', v.clientId)}</div>
    <div class="summary">${[
      ['Дата', fmt(v.date, { day: 'numeric', month: 'long', year: 'numeric' })],
      ['Время', v.time + ' – ' + end(v)],
      ['Мастер', v.staff || 'Любой мастер'],
      ['Услуга', v.service],
      ['Длительность', v.minutes + ' мин'],
      ['Стоимость', quote(v)],
    ]
      .map(([k, x]) => `<div>${k}<strong>${esc(x)}</strong></div>`)
      .join('')}</div>
    ${v.originalId ? btn('visit', 'Исходная запись № ' + v.originalId, 'soft', v.originalId) : ''}
    ${v.replacedBy ? btn('visit', 'Новая запись № ' + v.replacedBy, 'soft', v.replacedBy) : ''}
    ${v.pendingDelivery ? '<p>Уведомление в очереди отправки.</p>' : ''}
    ${active ? `<p>${demo ? 'В демо уведомления не отправляются.' : 'Бот уведомит клиента в Telegram.'}</p>` : ''}
    <div class="error" role="alert"></div>${active}</div>`,
    );
  }
  function client(id) {
    const c = db.clients.find((c) => c.id == id);
    const items = db.visits.filter((v) => v.clientId === c.id).sort((a, b) => order(b, a));
    openSheet(
      'Карточка клиента',
      `<div class="stack"><div class="row">${avatar(c.name)}
    <div><h3>${esc(c.name)}</h3><small>${esc(c.phone || 'Телефон не указан')}</small></div></div>
    ${btn('fromClient', icon('plus') + 'Новая запись', 'primary', id)}
    <h3>История записей</h3><div class="list">${items.map(visitRow).join('') || empty('Записей пока нет')}</div></div>`,
    );
  }
  function editStaff(name) {
    const p = staffByName(name) || { name: '', active: true, week: Array(7).fill('10:00-21:00') };
    openSheet(
      name ? 'График мастера' : 'Новый мастер',
      `<form class="stack" data-form="staff">
    ${field('Имя мастера', 'name', p.name, 'text', name ? 'readonly' : 'maxlength="60"')}
    ${check('Доступен для записи', 'active', p.active)}
    <h3>Еженедельные смены</h3><p>Время студии, с 10:00 до 21:00. Сними отметку для выходного.</p>
    <div>${p.week
      .map((w, i) => {
        const [a, b] = (w === '-' ? '10:00-21:00' : w).split('-');
        return `<div class="shift">${check(days[i], 'day' + i, w !== '-')}
        <input type="time" name="a${i}" aria-label="Начало, ${days[i]}" min="10:00" max="20:59" required value="${a}">
        – <input type="time" name="b${i}" aria-label="Конец, ${days[i]}" min="10:01" max="21:00" required value="${b}"></div>`;
      })
      .join('')}</div>
    ${!name ? '<p>После сохранения назначь мастера на нужные услуги в разделе «Услуги».</p>' : ''}${submit()}</form>`,
    );
  }
  function editService(id) {
    const s = db.services.find((s) => s.id == id) || {
      name: '',
      active: true,
      staff: [],
      price: 1500,
      minutes: 60,
    };
    openSheet(
      id ? 'Изменить услугу' : 'Новая услуга',
      `<form class="stack" data-form="services" data-id="${id}">
    ${field('Название', 'name', s.name, 'text', id ? 'readonly' : 'maxlength="100"')}
    <div class="pair">${field('Цена, ₽', 'price', s.price, 'number', 'min="1" max="10000000"')}${field('Длительность, мин', 'minutes', s.minutes, 'number', 'min="5" max="660"')}</div>
    ${check('Цена «от»', 'startingAt', s.startingAt)}${check('Принимать новые записи', 'active', s.active)}
    <h3>Мастера</h3>${db.staff.map((p) => check(p.name + (p.active ? '' : ' · неактивен'), 'staff', s.staff.includes(p.name), p.name)).join('')}
    <p>Новые цены и длительность действуют для новых записей. Оформленные визиты сохранят прежние условия.</p>${submit()}</form>`,
    );
  }
  function newVisit({ old, person, hour, clientId } = {}) {
    const choices = db.services.filter(
      (s) => s.active && s.staff.some((n) => staffByName(n)?.active) && (!old || old.service === s.name),
    );
    if (!choices.length || !db.clients.length) {
      openSheet(
        'Запись недоступна',
        empty(
          !db.clients.length
            ? 'Сначала клиенту нужно написать боту в Telegram.'
            : 'Проверь, что услуга активна и ей назначен мастер.',
        ),
      );
      return;
    }
    const c = db.clients.find((c) => c.id == clientId) || (db.clients.length === 1 ? db.clients[0] : null);
    const d = old?.date || (day >= db.today ? day : db.today);
    const selected = choices.find((s) => s.staff.includes(person || filter)) || choices[0];
    openSheet(
      old ? 'Перенести запись' : 'Новая запись',
      `<form class="stack" data-form="visits" data-id="${old?.id || ''}">
    ${
      old
        ? `<h3>${esc(old.name)}</h3><p>${esc(old.service)} · ${fmt(old.date)} в ${old.time}<br>Прежнее время освободится после переноса.</p>`
        : select(
            'Клиент Telegram',
            'clientId',
            (c ? '' : '<option disabled selected value="">Выберите клиента</option>') +
              db.clients.map((x) => op(x.id, x.name + ' · ' + (x.phone || '№ ' + x.id), x === c)).join(''),
          ) +
          field('Имя', 'name', c?.name, 'text', 'maxlength="100"') +
          field('Телефон', 'phone', c?.phone, 'tel', 'maxlength="30"') +
          select(
            'Услуга',
            'service',
            choices.map((s) => op(s.name, s.name + ' · ' + quote(s), s === selected)).join(''),
          )
    }
    ${select('Мастер', 'staff', '')}
    <div class="pair">${field('Дата', 'date', d, 'date', `min="${db.today}" max="9999-12-31"`)}
      ${field('Время', 'time', hour || old?.time || '10:00', 'time', 'min="10:00" max="20:59"')}</div>
    <div id="slots"></div>
    <p>${demo ? 'Изменения действуют до перезагрузки демо.' : 'Запись сразу подтвердится. Бот отправит клиенту уведомление.'}</p>
    ${submit(old ? 'Перенести' : 'Создать запись')}</form>`,
    );
    const form = dialog.querySelector('form'),
      el = form.elements;
    function setStaff(who) {
      const s = db.services.find((s) => s.name === (old?.service || el.service.value));
      el.staff.innerHTML = s.staff
        .filter((n) => staffByName(n)?.active)
        .map((n) => op(n, n, n === who))
        .join('');
    }
    function slots() {
      if (!el.date.value || !el.date.validity.valid) {
        $('#slots').innerHTML = '';
        return;
      }
      const staff = el.staff.value,
        date = el.date.value;
      const length = old?.minutes || db.services.find((s) => s.name === el.service.value).minutes;
      const work = shift(staffByName(staff), date);
      const [a, b] = work === '-' ? [0, 0] : work.split('-').map(minutes);
      const free = (t) =>
        t >= a &&
        t + length <= b &&
        date + time(t) > db.today + db.now &&
        !db.visits.some(
          (v) =>
            v.id !== old?.id &&
            v.date === date &&
            confirmed(v) &&
            (!v.staff || v.staff === staff) &&
            t < minutes(end(v)) &&
            t + length > minutes(v.time),
        );
      const options = range(22)
        .map((i) => 600 + i * 30)
        .filter(free);
      if (!hour && !old && !free(minutes(el.time.value)) && options.length) el.time.value = time(options[0]);
      $('#slots').innerHTML =
        `<small>${work === '-' ? 'Выходной' : work + ' · ' + length + ' мин'} · ${options.length ? 'Свободное время с шагом 30 мин' : 'Нет вариантов с шагом 30 мин'}</small>
      <div class="slots">${options.map((t) => btn('time', time(t), 'soft', time(t))).join('')}</div>`;
    }
    form.onchange = (e) => {
      if (e.target.name === 'clientId') {
        const x = db.clients.find((c) => c.id == el.clientId.value);
        el.name.value = x.name;
        el.phone.value = x.phone;
      }
      if (e.target.name === 'service') setStaff(el.staff.value);
      if (['date', 'service', 'staff'].includes(e.target.name)) slots();
    };
    setStaff(old?.staff || person || filter);
    slots();
  }
  async function save(path, values, info) {
    if (saving) return;
    const scope = dialog.open ? dialog : main;
    const error = scope.querySelector('.error[role="alert"]');
    saving = true;
    ++generation;
    scope.setAttribute('aria-busy', 'true');
    try {
      const payload = { ...values, revision: db.revision };
      if (demo) demo.save(path, payload);
      else await request('/api/' + path, payload);
      if (dialog.open) dialog.close();
      if (values.date) {
        day = values.date;
        page = 'calendar';
        mode = 'day';
        filter = '';
      }
      toast(info);
      await refresh();
    } catch (e) {
      if (error) {
        error.textContent = e.message;
        error.scrollIntoView({ block: 'nearest' });
      } else toast(e.message);
    } finally {
      scope.removeAttribute('aria-busy');
      saving = false;
    }
  }
  document.addEventListener('submit', (e) => {
    e.preventDefault();
    const f = e.target,
      data = new FormData(f),
      obj = Object.fromEntries(data),
      id = Number(f.dataset.id) || null;
    switch (f.dataset.form) {
      case 'settings':
        return save('settings', { ...obj, assistant: data.has('assistant') }, 'Настройки обновлены');
      case 'services':
        return save(
          'services',
          {
            ...obj,
            id,
            price: +obj.price,
            minutes: +obj.minutes,
            active: data.has('active'),
            startingAt: data.has('startingAt'),
            staff: data.getAll('staff'),
          },
          'Услуга сохранена',
        );
      case 'staff':
        return save(
          'staff',
          {
            name: obj.name,
            create: !f.elements.name.readOnly,
            active: data.has('active'),
            week: range(7).map((i) => (data.has('day' + i) ? obj['a' + i] + '-' + obj['b' + i] : '-')),
          },
          'График сохранён',
        );
      case 'visits':
        return save(
          'visits',
          { ...obj, id, action: id ? 'move' : 'create', clientId: +obj.clientId || null },
          id ? 'Запись перенесена' : 'Запись создана',
        );
    }
  });
  document.addEventListener('input', (e) => {
    if (e.target.id === 'search') {
      query = e.target.value;
      $('#clients').innerHTML = clients();
    }
    if (e.target.name === 'greeting') $('#bubble').textContent = e.target.value;
  });
  document.addEventListener('change', (e) => {
    if (e.target.id === 'filter') {
      filter = e.target.value;
      render();
    }
  });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') document.body.classList.remove('menuOpen');
  });
  dialog.addEventListener('close', () => {
    if (!dialog.open) dialog.replaceChildren();
  });
  dialog.addEventListener('cancel', (e) => {
    if (saving) e.preventDefault();
  });
  document.addEventListener('click', async (e) => {
    const b = e.target.closest('[data-act]');
    if (!b || saving) return;
    const { act, id } = b.dataset;
    switch (act) {
      case 'menu':
        return document.body.classList.toggle('menuOpen');
      case 'close':
        return dialog.close();
      case 'nav':
        document.body.classList.remove('menuOpen');
        page = id;
        query = '';
        render();
        window.scrollTo(0, 0);
        break;
      case 'mode':
        mode = id;
        render();
        break;
      case 'day':
        day = id;
        mode = 'day';
        render();
        break;
      case 'prev':
      case 'next':
        navigate(act === 'prev' ? -1 : 1);
        break;
      case 'today':
        day = db.today;
        render();
        break;
      case 'visit':
        visit(visitById(id));
        break;
      case 'client':
        client(id);
        break;
      case 'staff':
        editStaff(id);
        break;
      case 'service':
        editService(id);
        break;
      case 'new':
        newVisit();
        break;
      case 'fromClient':
        newVisit({ clientId: id });
        break;
      case 'slot': {
        const rect = b.parentElement.getBoundingClientRect();
        newVisit({ person: id, hour: time(600 + 30 * Math.floor(((e.clientY - rect.top) * 22) / rect.height)) });
        break;
      }
      case 'time':
        dialog.querySelector('[name=time]').value = id;
        break;
      case 'move':
        newVisit({ old: visitById(id) });
        break;
      case 'cancel':
      case 'reject': {
        const v = visitById(id);
        openSheet(
          act === 'cancel' ? 'Отменить запись?' : 'Отклонить заявку?',
          `<div class="stack">
        <h3>${esc(v.name)}</h3><p>${fmt(v.date)} · ${v.time} · ${esc(v.service)}</p>
        <p>${demo ? 'Изменится только демо.' : 'Бот уведомит клиента в Telegram.'}</p>
        <div class="error" role="alert"></div>${btn('decide', act === 'cancel' ? 'Да, отменить' : 'Да, отклонить', 'danger', id)}${btn('visit', 'Назад', 'soft', id)}</div>`,
        );
        break;
      }
      case 'confirm':
      case 'decide': {
        const v = visitById(id);
        return save(
          'visits',
          { id: v.id, action: act === 'confirm' ? act : waiting(v) ? 'reject' : 'cancel', status: v.status },
          act === 'confirm' ? 'Заявка подтверждена' : waiting(v) ? 'Заявка отклонена' : 'Запись отменена',
        );
      }
      case 'reset':
        demo.reset();
        day = null;
        page = 'calendar';
        filter = '';
        mode = 'day';
        await refresh();
        toast('Демо восстановлено');
        break;
      case 'logout':
        try {
          await request('/logout', {});
          location.replace('/signin.html');
        } catch {
          toast('Проверьте подключение');
        }
        break;
      case 'retry':
        start();
        break;
    }
  });
  async function start() {
    try {
      if (!demo) token = (await (await request('/csrf')).json()).token;
      await refresh();
    } catch {
      main.innerHTML = btn('retry', 'Повторить подключение', 'primary');
    }
  }
  start();
  if (!demo)
    setInterval(() => {
      if (
        !document.hidden &&
        !saving &&
        !dialog.open &&
        page !== 'ai' &&
        !document.activeElement.matches('input, select, textarea')
      )
        refresh(true);
    }, 45000);
})();
