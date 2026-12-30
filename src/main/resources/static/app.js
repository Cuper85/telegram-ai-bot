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
    queue: 'Лист ожидания',
    business: 'Команда',
    team: 'Мастера',
    service: 'Услуги',
    chart: 'Аналитика',
    ai: 'ИИ-ассистент',
  };
  const modes = { day: 'День', week: 'Неделя', month: 'Месяц' };
  const owner = () => db.me.role === 'OWNER';
  const master = () => db.me.role === 'MASTER';
  const sections = () =>
    master()
      ? { business: 'Мой кабинет' }
      : owner()
        ? nav
        : Object.fromEntries(
            Object.entries(nav).filter(([id]) => ['calendar', 'inbox', 'clients', 'queue'].includes(id)),
          );
  const icons = {
    business:
      'M4 8h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2ZM8 8V4h8v4M2 13q10 4 20 0M12 14v3',
    expense: 'M5 2v20l4-2 3 2 3-2 4 2V2l-4 2-3-2-3 2zM9 10h6m-6 4h5',
    tune: 'M3 6h5m4 0h9M3 12h11m4 0h3M3 18h3m4 0h11M8 4h4v4H8zM14 10h4v4h-4zM6 16h4v4H6z',
    reward: 'M12 3L3 8v8l9 5 9-5V8ZM3 8l9 5 9-5m-9 5v8M8 5l9 5',
    star: 'M12 2l3 6.2L22 9l-5 5 1.3 7L12 17.6 5.7 21 7 14 2 9l7-.8Z',
    queue: 'M4 4h16M4 20h16M6 4v3l5 5-5 5v3M18 4v3l-5 5 5 5v3',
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
  const shift = (p, d) => workDay(p, d, db.rules).shift;
  const initials = (name) =>
    name
      .split(/\s+/)
      .slice(0, 2)
      .map((a) => a[0])
      .join('')
      .toUpperCase();
  const avatar = (name, i = 0) => `<span class="avatar c${i % 5}">${esc(initials(name))}</span>`;
  const empty = (text) => `<p class="empty">${esc(text)}</p>`;
  const pending = () => (db.visits || []).filter(waiting).sort(order);
  let people,
    crmTab = 'base',
    segment = 'all';
  let db,
    token,
    day,
    teamTab = 'overview',
    page = demo?.startTeam ? 'business' : demo?.startClients ? 'clients' : 'calendar',
    mode = demo?.startTeam ? 'week' : 'day',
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
      if (master()) page = 'business';
      people = master() ? new Map() : clientMetrics(db);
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

  const kinds = {
    SHIFT: 'Особая смена',
    VACATION: 'Отпуск',
    SICK: 'Больничный',
    OFF: 'Выходной',
    LUNCH: 'Обед',
    BUFFER: 'Технический перерыв',
  };
  const methods = { CARD: 'Карта', CASH: 'Наличные', TRANSFER: 'Перевод' };
  const account = (v) => v.account || v.id;
  const ledger = (v) => db.payments.filter((p) => p.account === account(v));
  const sum = (items, fn) => items.reduce((s, i) => s + fn(i), 0);
  const paid = (v) => sum(ledger(v), (p) => p.amount);
  const due = (v) => (v.finalPrice ?? v.price ?? 0) - (v.discount || 0) - (v.redeemed || 0);
  const customer = (id) => db.clients.find((c) => c.id == id);
  const shortDate = (d) => fmt(d, { day: 'numeric', month: 'short', year: 'numeric' });
  const line = (label, v) => `<div>${esc(label)}<strong>${esc(v)}</strong></div>`;
  const monthDay = (d) => fmt(d, { day: 'numeric', month: 'short' });
  const area = (text, id, value, max) =>
    `<label>${text}<textarea rows="3" name="${id}" maxlength="${max}">${esc(value)}</textarea></label>`;
  function profile(id) {
    const c = customer(id) || {};
    openSheet(
      id ? 'Данные клиента' : 'Новый клиент',
      `<form class="stack" data-form="clients" data-id="${id}">
      ${field('Имя и фамилия', 'name', c.name, 'text', 'maxlength="100"')}
      <label>Телефон<input type="tel" name="phone" value="${esc(c.phone)}" placeholder="+7 900 000-00-00" maxlength="30" ${c.telegram ? '' : 'required'}></label>
      <label>День рождения · без года<input type="text" name="birthday" placeholder="ДД.ММ" inputmode="text" pattern="[0-9]{2}[.][0-9]{2}" maxlength="5" value="${esc(birthdayText(c))}"></label>
      ${c.telegram ? check('Клиент согласился получать приглашения, поздравления и запросы отзывов в Telegram', 'consent', c.consent) : ''}
      ${area('Предпочтения', 'preferences', c.preferences, 1000)}
      ${area('Заметки администратора', 'notes', c.notes, 2000)}
      <p>${c.telegram ? 'Контакт связан с Telegram.' : 'Связь по телефону. Бот не будет отправлять сообщения.'} Заметки и предпочтения видны только в панели.</p>
      ${submit(id ? 'Сохранить' : 'Добавить клиента')}</form>`,
    );
  }
  function rulesFor(name) {
    const records = db.rules.filter((r) => r.staff === name).sort((a, b) => a.first.localeCompare(b.first));
    return `<section class="stack"><div class="row"><h3 class="grow">Изменения графика</h3>${btn('addRule', icon('plus', 16) + 'Добавить', 'soft', name)}</div>
      ${records.map((r) => `<div class="row line"><div class="grow"><strong>${kinds[r.kind]}</strong><small>${shortDate(r.first)}${r.last !== r.first ? ' – ' + shortDate(r.last) : ''} ${r.start ? ' · ' + r.start.slice(0, 5) + '–' + r.end.slice(0, 5) : ''}</small></div>${btn('removeRule', icon('close', 17), 'round', r.id, 'Убрать изменение')}</div>`).join('') || '<p>Здесь можно назначить смену на дату, отметить отпуск, больничный или перерыв.</p>'}</section>`;
  }
  function editRule(name) {
    const first = day >= db.today ? day : db.today;
    openSheet(
      'Изменение графика',
      `<form class="stack" data-form="rules">
      ${field('Мастер', 'staff', name, 'text', 'readonly')}
      ${select(
        'Тип изменения',
        'kind',
        Object.entries(kinds)
          .map(([k, l]) => op(k, l, k === 'LUNCH'))
          .join(''),
      )}
      <div class="pair">${field('Начало периода', 'first', first, 'date')}${field('Конец включительно', 'last', first, 'date')}</div>
      <div class="pair" id="workHours">${field('С', 'start', '13:00', 'time', 'min="10:00" max="20:59"')}${field('До', 'end', '14:00', 'time', 'min="10:01" max="21:00"')}</div>
      <p>Применяется каждый день указанного периода. Особая смена заменяет обычную. Больничный и отпуск закрывают день целиком.</p>
      ${submit('Применить к графику')}${btn('staff', 'Назад', 'soft', name)}</form>`,
    );
    const el = dialog.querySelector('form').elements;
    el.kind.onchange = () => {
      const off = ['OFF', 'SICK', 'VACATION'].includes(el.kind.value);
      $('#workHours').hidden = off;
      el.start.disabled = el.end.disabled = off;
      if (!off) {
        el.start.value = el.kind.value === 'SHIFT' ? '10:00' : '13:00';
        el.end.value = el.kind.value === 'SHIFT' ? '21:00' : '14:00';
      }
    };
    el.first.onchange = () => {
      if (el.first.value > el.last.value) el.last.value = el.first.value;
    };
  }
  function blocks(p, d) {
    const w = workDay(p, d, db.rules);
    let cursor = 600;
    const area = (a, b) => `top:calc(var(--hour)*${(a - 600) / 60});height:calc(var(--hour)*${(b - a) / 60})`;
    let html = '';
    for (const [a, b] of [...w.free, [1260, 1260]]) {
      if (cursor < a) html += `<div class="off" style="${area(cursor, a)}"></div>`;
      if (a < b && d >= db.today)
        html += `<button type="button" tabindex="-1" aria-label="Добавить запись" class="slot" data-act="slot" data-id="${esc(p.name)}" style="${area(a, b)}"></button>`;
      cursor = b;
    }
    if (w.shift !== '-')
      for (const br of w.breaks) {
        const label = kinds[br.kind] + ' · ' + time(br.from) + '–' + time(br.to);
        html += `<button class="breakLabel" type="button" data-act="staff" data-id="${esc(p.name)}" style="${area(br.from, br.to)}" title="${label}">${label}</button>`;
      }
    return html;
  }
  function reminder() {
    openSheet(
      'Напоминания',
      `<form class="stack" data-form="reminders">
      <div class="summary">${line('Канал', 'Telegram')}${line('Сейчас', db.reminderMinutes ? 'За ' + db.reminderMinutes + ' мин' : 'Выключены')}</div>
      ${field('За сколько минут до визита', 'minutes', db.reminderMinutes, 'number', 'min="0" max="10080"')}
      <div class="slots">${[
        [0, 'Выключить'],
        [60, '1 час'],
        [120, '2 часа'],
        [1440, 'Сутки'],
        [2880, '2 дня'],
      ]
        .map(([v, l]) => btn('lead', l, 'soft', v))
        .join('')}</div>
      <p>Одно напоминание на подтверждённый визит. Изменение действует и на предстоящие визиты, если время уведомления ещё не наступило. Уже отправленные сообщения не дублируются.</p>
      ${submit('Сохранить настройки')}</form>`,
    );
  }
  function payment(v) {
    const received = paid(v),
      total = due(v),
      history = ledger(v),
      cancelled = !confirmed(v);
    const editable = !v.price || v.startingAt;
    openSheet(
      'Оплата · №' + v.id,
      `<form class="stack" data-form="payments" data-id="${v.id}">
      <div><h3>${esc(v.name)}</h3><small>${esc(v.service)} · ${shortDate(v.date)}</small></div>
      <div class="pair">${field('Стоимость, ₽', 'price', v.finalPrice ?? v.price, 'number', `min="${v.price || 1}" max="10000000" ${editable && !cancelled ? '' : 'readonly'}`)}
      ${field('Скидка, ₽', 'discount', v.discount || 0, 'number', cancelled ? 'readonly' : 'min="0"')}</div>
      ${field('Списать бонусы · 1 бонус = 1 ₽', 'redeemed', v.redeemed || 0, 'number', cancelled ? 'readonly' : 'min="0"')}
      <small id="allowance"></small>
      <div class="summary" id="balance"></div>
      ${select('Операция', 'operation', (!cancelled ? op('charge', 'Принять оплату', total > received) + op('terms', 'Только изменить стоимость или скидку', false) : '') + (received ? op('refund', 'Оформить возврат', cancelled) : ''))}
      <div id="paymentFields" class="pair">${field('Сумма, ₽', 'amount', 1, 'number', 'min="1"')}
      ${select(
        'Способ',
        'method',
        Object.entries(methods)
          .map(([k, l]) => op(k, l))
          .join(''),
      )}</div>
      <p>Здесь фиксируются уже проведённые расчёты. Деньги с карты не списываются.</p>
      ${submit('Сохранить операцию')}
      ${
        history.length
          ? `<h3>История расчётов</h3>${history
              .toReversed()
              .map(
                (p) =>
                  `<div class="row line"><div class="grow">${methods[p.method]}<small>${shortDate(p.date)} · ${p.time}</small></div><strong>${rub(p.amount)}</strong></div>`,
              )
              .join('')}`
          : ''
      }</form>`,
    );
    const f = dialog.querySelector('form'),
      el = f.elements;
    function recalc() {
      const available =
        people.get(v.clientId).points + (v.redeemed || 0) - Math.floor((received * (v.rewardRate || 0)) / 100);
      const subtotal = +el.price.value - +el.discount.value;
      const limit = Math.max(v.redeemed || 0, Math.min(available, Math.floor((subtotal * db.crm.spend) / 100)));
      el.redeemed.max = limit;
      $('#allowance').textContent =
        'Доступно к списанию · ' + limit + ' бонусов. Лимит ' + db.crm.spend + '% после скидки.';
      const balance = subtotal - +el.redeemed.value - received;
      $('#balance').innerHTML =
        line('Получено', rub(received)) + line(balance < 0 ? 'К возврату' : 'Остаток', rub(Math.abs(balance)));
      const off = el.operation.value === 'terms';
      $('#paymentFields').hidden = off;
      el.amount.disabled = el.method.disabled = off;
      el.amount.value = el.operation.value === 'refund' ? received : Math.max(balance, 0);
    }
    el.redeemed.oninput = el.price.oninput = el.discount.oninput = el.operation.onchange = recalc;
    if (!cancelled && total === received && v.price) el.operation.value = 'terms';
    recalc();
  }
  function finance(data, list) {
    const indexed = new Map(db.visits.map((v) => [v.id, v]));
    const tx = db.payments.filter(
      (p) => list.includes(p.date) && (!filter || indexed.get(p.visitId)?.staff === filter),
    );
    const income = sum(tx, (p) => Math.max(0, p.amount)),
      refunds = sum(tx, (p) => Math.max(0, -p.amount));
    const discounts = sum(data.rows, (v) => v.discount || 0);
    const redeemed = sum(data.rows, (v) => v.redeemed || 0);
    const outstanding = sum(data.rows, (v) => Math.max(0, due(v) - paid(v)));
    const trend = list.map((d) => ({
      d,
      amount: sum(
        tx.filter((p) => p.date === d),
        (p) => p.amount,
      ),
    }));
    const max = Math.max(1, ...trend.map((x) => Math.abs(x.amount)));
    const count = new Set(tx.filter((p) => p.amount > 0).map((p) => p.account)).size;
    return `<section class="finance stack"><div class="moneyTop">
      <div><small>Фактическая выручка</small><h1>${rub(income - refunds)}</h1><small>Поступления за вычетом возвратов</small></div>
      <div><small>Скидки по визитам</small><h2>${rub(discounts)}</h2><small>Списано бонусов · ${redeemed}</small></div>
      <div><small>Остаток к оплате</small><h2>${rub(outstanding)}</h2></div>
      <div><small>Возвраты</small><h2>${rub(refunds)}</h2></div></div>
      <div class="panel stack"><div class="row"><h3 class="grow">Поступления · ${rub(income)}</h3><small>На оплаченный визит · ${count ? rub(Math.round(income / count)) : '—'}</small></div>
      ${list.length > 1 ? `<div class="moneyTrend">${trend.map(({ d, amount }) => btn('day', `<i style="height:${Math.max(2, (Math.abs(amount) * 82) / max)}px" class="${amount < 0 ? 'negative' : ''}"></i><small>${+d.slice(-2)}</small>`, 'barDay', d, fmt(d) + ' · ' + rub(amount))).join('')}</div>` : ''}
      <div class="channels">${Object.entries(methods)
        .map(
          ([k, l]) =>
            `<div><small>${l}</small><strong>${rub(
              sum(
                tx.filter((p) => p.method === k),
                (p) => p.amount,
              ),
            )}</strong></div>`,
        )
        .join('')}</div>
      <p>Поступления и возвраты учитываются по дате операции. План, скидки и остаток рассчитываются по датам визитов.</p></div>
      <details class="panel"><summary>История операций · ${tx.length}</summary>${
        tx
          .toReversed()
          .map((p) =>
            btn(
              'visit',
              `<div class="grow">${esc(indexed.get(p.visitId)?.name)}<small>${monthDay(p.date)} · ${p.time} · ${methods[p.method]}</small></div><strong>${rub(p.amount)}</strong>`,
              'listRow',
              p.visitId,
            ),
          )
          .join('') || empty('За период операций нет')
      }</details></section>`;
  }

  function queueView() {
    const open = db.waitlist
      .filter((w) => ['WAITING', 'OFFERED'].includes(w.state) && w.last >= db.today)
      .sort((a, b) => Number(b.state === 'OFFERED') - Number(a.state === 'OFFERED') || a.id - b.id);
    return `<div class="stack"><div class="row notice">${icon('clock', 23)}<div class="grow">При отмене или переносе визита подходящие клиенты получают предложение.<small>Бот сам напишет в Telegram. Клиентам без Telegram нужно позвонить. Время получит тот, кто первым подтвердит визит.</small></div></div>
      ${demo && db.visits.some((v) => v.id === 102 && confirmed(v)) ? '<p>Попробуй отменить сегодняшний визит на 14:30 у Анны Беловой. В этом разделе появится предложение для клиента.</p>' : ''}
      <div class="panel list">${
        open
          .map((w) =>
            btn(
              'waitDetail',
              `${avatar(w.name, w.id)}<div class="grow"><strong>${esc(w.name)}</strong><small>${esc(w.service)} · ${esc(w.offeredStaff || w.staff || 'Любой мастер')}</small>${w.state === 'OFFERED' ? `<small class="offerTime">${monthDay(w.offered.slice(0, 10))} в ${w.offered.slice(11, 16)}</small>` : `<small>${monthDay(w.first)} – ${monthDay(w.last)} · ${w.start.slice(0, 5)}–${w.end.slice(0, 5)}</small>`}</div>
      <span class="tag ${w.state === 'OFFERED' ? 'c2' : 'c1'}">${w.state === 'OFFERED' ? (w.telegram ? (w.pending ? 'К отправке' : 'Предложено') : 'Позвонить') : 'Ожидает'}</span>${icon('next', 16)}`,
              'listRow',
              w.id,
            ),
          )
          .join('') || empty('Добавьте клиента, который хочет получить свободное время.')
      }</div></div>`;
  }
  function waitDetail(id) {
    const w = db.waitlist.find((w) => w.id == id);
    const offered = w.state === 'OFFERED';
    openSheet(
      'Лист ожидания',
      `<div class="stack">
      <div class="row">${avatar(w.name, w.id)}<div><h3>${esc(w.name)}</h3><small>${esc(w.phone)}</small></div></div>
      <div class="summary">${line('Услуга', w.service) + line('Мастер', w.staff || 'Любой мастер') + line('Даты', shortDate(w.first) + ' – ' + shortDate(w.last)) + line('Время', w.start.slice(0, 5) + '–' + w.end.slice(0, 5))}</div>
      ${offered ? `<div class="notice"><h3>${shortDate(w.offered.slice(0, 10))} · ${w.offered.slice(11, 16)}</h3>${esc(w.offeredStaff)}<small>${demo ? 'Демо без отправки сообщений.' : w.telegram ? 'Клиент может принять предложение в Telegram.' : 'Свяжитесь с клиентом по телефону.'} Подтверждайте только с согласия клиента.</small></div>` : ''}
      <div role="alert" class="error"></div>
      ${offered ? btn('take', 'Клиент согласен · записать', 'primary', id) + btn('skip', 'Ждать другое время', 'soft', id) : ''}
      ${btn('stop', 'Убрать из листа ожидания', 'danger', id)}</div>`,
    );
  }
  function newWait(id) {
    const clients = db.clients.filter((c) => c.phone);
    const items = db.services.filter((s) => s.active && s.staff.some((n) => staffByName(n)?.active));
    if (!clients.length || !items.length)
      return openSheet('Лист ожидания', empty('Нужны клиент с телефоном и активная услуга.'));
    openSheet(
      'Добавить в лист ожидания',
      `<form class="stack" data-form="waitlist">
      ${select('Клиент', 'clientId', (id ? '' : '<option value="" disabled selected>Выберите клиента</option>') + clients.map((c) => op(c.id, c.name + ' · ' + c.phone, c.id == id)).join(''))}
      ${select('Услуга', 'service', items.map((s) => op(s.name, s.name + ' · ' + s.minutes + ' мин')).join(''))}
      ${select('Мастер', 'staff', '')}
      <div class="pair">${field('С даты', 'first', db.today, 'date', `min="${db.today}"`)}${field('По дату', 'last', add(db.today, 7), 'date', `min="${db.today}"`)}</div>
      <div class="pair">${field('Не раньше', 'start', '10:00', 'time')}${field('Закончить до', 'end', '21:00', 'time')}</div>
      ${check('Клиент согласен получать предложения об освободившемся времени', 'consent', false)}
      ${submit('Добавить в лист ожидания')}</form>`,
    );
    const el = dialog.querySelector('form').elements;
    el.service.onchange = () => {
      el.staff.innerHTML =
        op('*', 'Любой мастер') +
        items
          .find((x) => x.name === el.service.value)
          .staff.filter((n) => staffByName(n)?.active)
          .map((n) => op(n, n))
          .join('');
    };
    el.service.onchange();
    el.first.onchange = () => {
      if (el.first.value > el.last.value) el.last.value = el.first.value;
    };
  }
  const notificationText = (id) =>
    demo
      ? 'Демо без отправки сообщений.'
      : customer(id)?.telegram
        ? 'Бот уведомит клиента в Telegram.'
        : 'Клиент без Telegram. Свяжитесь с ним по телефону.';

  function header() {
    const count = pending().length;
    const offers = (db.waitlist || []).filter((w) => w.state === 'OFFERED' && w.last >= db.today).length;
    sidebar.innerHTML = `<div class="logo"><img src="mark.svg" alt="">Luna <em>AI</em></div>
    <div class="studio">${icon('studio')}<strong>${esc(db.settings.title)}</strong></div>
    <nav>${Object.entries(sections())
      .map(
        ([id, name], i) =>
          (i === 0 ? '<h6>Рабочее место</h6>' : i === 4 ? '<h6>Управление</h6>' : '') +
          btn(
            'nav',
            icon(id) +
              name +
              (id === 'queue' && offers ? `<b class="badge">${offers}</b>` : '') +
              (id === 'inbox' && count ? `<b class="badge">${count}</b>` : ''),
            page === id ? 'selected' : '',
            id,
          ),
      )
      .join('')}</nav>
    <div class="spacer"></div>
    ${owner() ? btn('nav', `<div class="glow">${icon('ai', 22)}</div><div><strong>Luna AI</strong><small class="status ${db.settings.assistant && db.keyConfigured ? 'on' : ''}">${db.settings.assistant && db.keyConfigured ? 'Ассистент активен' : db.settings.assistant ? 'Нужен ключ ИИ' : 'ИИ выключен'}</small></div>${icon('arrow', 16)}`, 'botCard', 'ai') : ''}
    <div class="owner">${avatar(db.me.login, 3)}<div class="grow"><strong>${teamRoles[db.me.role]}</strong><small>${demo ? 'Демо-режим' : esc(db.me.login)}</small></div>${demo ? btn('reset', icon('refresh'), 'round', '', 'Сбросить демо') : btn('logout', icon('logout'), 'round', '', 'Выйти')}</div>`;
    const actions = {
      calendar: ['new', 'Новая запись'],
      queue: ['newWait', 'Добавить в лист'],
      clients: ['profile', 'Добавить клиента'],
      business: owner() && ['overview', 'costs'].includes(teamTab) ? ['addExpense', 'Добавить расход'] : null,
      team: ['staff', 'Добавить мастера'],
      service: ['service', 'Добавить услугу'],
    };
    const act = actions[page];
    main.innerHTML = `<header>${btn('menu', icon('menu', 23), 'round burger', '', 'Меню')}<img class="mobileMark" src="mark.svg" alt="Luna AI"><h1>${sections()[page]}</h1>
    <div class="headerRight">${
      demo
        ? `<label class="rolePick">${icon('team', 16)}<select id="demoRole" aria-label="Роль в демо">${demo
            .roles()
            .map((a) =>
              op(
                a.login,
                a.staff || teamRoles[a.role] + (a.role === 'MANAGER' ? ' · ' + a.login : ''),
                a.login === db.me.login,
              ),
            )
            .join('')}</select></label>`
        : ''
    }<span class="zone"  title="Время студии">${icon('clock', 16)}${esc(db.now)} · ${esc(db.zone === 'Europe/Moscow' ? 'Москва' : db.zone)}</span>
    ${owner() && page === 'calendar' ? btn('reminder', icon('clock', 17) + '<span>Напоминания</span>', 'soft remindBtn', '', 'Напоминания') : ''}
    ${master() ? '' : btn('nav', icon('bell', 20) + (count ? '<i></i>' : ''), 'round alert', 'inbox', 'Заявки')}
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
    const rows = visits.filter((v) => confirmed(v) && v.attended !== false);
    const people = db.staff.filter((p) =>
      filter ? p.name === filter : p.active || visits.some((v) => live(v) && v.staff === p.name),
    );
    const load = people.map((p) => {
      const available = list.reduce((sum, d) => {
        return sum + workDay(p, d, db.rules).free.reduce((n, [a, b]) => n + b - a, 0);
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
    const value = rows.reduce((n, r) => n + due(r), 0);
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
        return `<div class="lane c${index % 5}"><div class="head">${avatar(p.name, index)}
        <div><strong>${esc(p.name)}</strong><small>${p.unknown ? 'Нужно назначить' : work === '-' ? kinds[workDay(p, day, db.rules).closed] || 'Выходной' : work.replace('-', ' – ')}</small></div>
        <span class="counter">${list.length}</span></div>
        <div class="hours">${p.unknown ? '' : blocks(p, day)}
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
      item.value += due(row);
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
    <p>Сумма по подтверждённым визитам с учётом скидок. Старые записи без цены не входят в сумму.</p></div></div>`;
  }
  function calendar() {
    const list = period(),
      data = dataFor(list);
    return (
      stats(list, data.values) +
      toolbar(list) +
      (page === 'chart'
        ? finance(data, list) + analytics(data)
        : mode === 'day'
          ? timeline(data)
          : grid(list, data)) +
      (page === 'calendar'
        ? '<div class="legend"><span>Подтверждено</span><span>Ждёт ответа</span><span>Вне смены</span></div>'
        : '')
    );
  }
  function status(v) {
    if (v.attended === true) return 'Состоялся';
    if (v.attended === false) return 'Неявка';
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
  const birthdayText = (c) => c.birthday?.split('-').reverse().join('.') || '';
  const segmentNames = {
    all: 'Все',
    regular: 'Постоянные',
    recent: '1–2 визита',
    new: 'Без визитов',
    lost: 'Давно не были',
    birthday: 'День рождения',
  };
  const tags = {
    regular: ['Постоянный', 2],
    recent: ['1–2 визита', 0],
    new: ['Без визитов', 1],
    lost: ['Давно не был', 4],
  };
  const segmentTag = (p) => `<span class="tag c${tags[p.segment][1]}">${tags[p.segment][0]}</span>`;
  const campaigns = { REVIEW: 'Запрос отзыва', RETURN: 'Повторный визит', BIRTHDAY: 'День рождения' };
  const reviews = () => db.visits.filter((v) => v.rating).sort((a, b) => order(b, a));
  const averageRating = (rows) =>
    rows.length ? (sum(rows, (v) => v.rating) / rows.length).toFixed(1).replace('.', ',') : '—';
  const stars = (v) =>
    `<span class="rating" aria-label="Оценка ${v.rating} из 5">${'★'.repeat(v.rating)}<span>${'★'.repeat(5 - v.rating)}</span></span>`;
  function visitCrm(v) {
    if (!confirmed(v) || v.date + end(v) > db.today + db.now) return '';
    if (v.attended == null)
      return `<div class="notice stack"><div><h3>Как прошёл визит?</h3><small>После отметки посещения начислим ${db.crm.earn}% бонусами с суммы оплаты.</small></div><div class="pair">${btn('attendance', 'Визит состоялся', 'primary', v.id)}${btn('missed', 'Неявка', 'soft', v.id)}</div></div>`;
    if (!v.attended) return '';
    return (
      `<div class="row">${icon('reward')}<span class="grow">Начислено бонусов</span><strong>+${Math.floor((paid(v) * v.rewardRate) / 100)}</strong></div>` +
      (v.rating
        ? `<div class="notice">${stars(v)}<p>${esc(v.feedback)}</p></div>`
        : btn('review', 'Внести отзыв клиента', 'soft', v.id))
    );
  }

  const scorePicker = () =>
    `<div class="scorePicker">${[1, 2, 3, 4, 5].map((n) => `<label><input required type="radio" name="score" value="${n}"><span>${n} ★</span></label>`).join('')}</div>`;
  function reviewForm(id) {
    const v = visitById(id);
    openSheet(
      'Отзыв о визите',
      `<form class="stack" data-id="${v.id}" data-form="reviews">
      <div><h3>${esc(v.name)}</h3><small>${esc(v.service)} · ${fmt(v.date)}</small></div>
      <p>Внесите оценку со слов клиента. Для одного визита можно сохранить один отзыв.</p>
      ${scorePicker()}
      ${area('Комментарий', 'comment', '', 800)}${submit('Сохранить отзыв')}</form>`,
    );
  }
  function crmSettings() {
    const s = db.crm;
    openSheet(
      'Настройки клиентской базы',
      `<form class="stack" data-form="crm">
      <h3>Программа лояльности</h3><div class="pair">
      ${field('Начисление, %', 'earn', s.earn, 'number', 'min="0" max="100"')}
      ${field('Лимит списания, %', 'spend', s.spend, 'number', 'min="0" max="100"')}</div>
      <p>Один бонус равен одному рублю. Начисление фиксируется при отметке визита и пересчитывается при возврате. Лимит применяется к сумме после скидки.</p>
      <h3>Интервалы в днях</h3><div class="pair">${field('До приглашения', 'after', s.after, 'number', 'min="1" max="730"')}${field('До «Давно не были»', 'inactive', s.inactive, 'number', 'min="1" max="730"')}</div>
      <h3>Сообщения в Telegram</h3>
      ${check('Запрашивать оценку после визита', 'review', s.review)}
      ${check('Приглашать на повторный визит', 'invite', s.invite)}
      ${check('Поздравлять с днём рождения', 'birthday', s.birthday)}
      <p>${demo ? 'Демонстрация без отправки сообщений.' : 'Сообщения будут отправляться с 10:00 до 20:00 по времени студии только с согласия клиента. Отписка через /stopcrm.'}</p>${submit('Сохранить настройки')}</form>`,
    );
  }

  function crmPage() {
    const all = [...people.values()],
      scores = reviews(),
      count = (key) => all.filter((p) => matches(p, key)).length;
    const tabs = { base: 'Клиенты', reviews: 'Отзывы', auto: 'Автоматизация' };
    if (!owner()) delete tabs.auto;
    const banner = `<div class="crmNav"><div class="seg">${Object.entries(tabs)
      .map(([key, label]) => btn('crmTab', label, key === crmTab ? 'active' : '', key))
      .join('')}</div>
    ${owner() ? btn('crmSettings', icon('tune', 17) + 'Настройки', 'soft') : ''}</div>`;
    if (crmTab === 'reviews') return banner + reviewList(scores);
    if (crmTab === 'auto') return banner + automation(all);
    const cards = [
      ['clients', 'Всего клиентов', all.length, 'all', 'Вся база'],
      ['reward', 'Постоянные', count('regular'), 'regular', 'От трёх визитов'],
      ['clock', 'Давно не были', count('lost'), 'lost', 'От ' + db.crm.inactive + ' дней без визита'],
      ['star', 'Средняя оценка', averageRating(scores), 'reviews', 'Отзывов · ' + scores.length],
    ];
    return (
      banner +
      `<div class="crmStats">${cards.map(([ico, label, value, key, hint], i) => btn(key === 'reviews' ? 'crmTab' : 'segment', `<div class="row">${icon(ico, 18)}${label}</div><strong>${value}</strong><small>${hint}</small>`, 'panel crmMetric c' + [0, 2, 4, 1][i], key)).join('')}</div>
    <div class="crmTools"><div class="search">${icon('search')}<input type="search" id="search" aria-label="Найти клиента" placeholder="Поиск по имени или телефону" value="${esc(query)}"></div>
      <div class="crmFilters">${Object.entries(segmentNames)
        .map(([key, label]) =>
          btn(
            'segment',
            label + (key === 'birthday' ? ` · ${count(key)}` : ''),
            segment === key ? 'chosen' : '',
            key,
          ),
        )
        .join('')}</div>
    </div>
    <div class="panel crmTable">
      <div class="personRow captions"><div>Клиент</div><div>Сегмент</div><div>Визиты</div><div>Оплачено</div><div>Бонусы</div><span></span></div>
      <div id="clients">${clients()}</div>
    </div>`
    );
  }
  function matches(p, key) {
    return key === 'all' || p.segment === key || (key === 'birthday' && p.birthday);
  }
  function clients() {
    const list = [...people.values()].filter(
      (p) =>
        matches(p, segment) &&
        [p.c.name, p.c.phone, String(p.c.phone).replace(/\D/g, '')]
          .join(' ')
          .toLowerCase()
          .includes(query.trim().toLowerCase()),
    );
    return (
      list
        .map((p) => {
          const c = p.c;
          return btn(
            'client',
            `<div class="row">${avatar(c.name, c.id - 1)}<div class="grow"><strong>${esc(c.name)}${p.birthday ? ' · 🎂' : ''}</strong><small>${esc(c.phone || 'Телефон не указан')}</small></div></div>
        <div>${segmentTag(p)}</div>
        <div>${p.count}<small>${p.last ? shortDate(p.last) : 'Нет посещений'}</small></div>
        <div>${rub(p.total)}<small>${p.count ? 'Средний чек · ' + rub(p.average) : 'Нет оплат за визиты'}</small></div>
        <div class="pointValue">${icon('reward', 16)}${p.points.toLocaleString('ru')}</div>${icon('next', 16)}`,
            'personRow',
            c.id,
          );
        })
        .join('') || empty('По выбранным условиям клиентов нет.')
    );
  }
  function reviewList(rows) {
    return `<div class="stack"><div class="notice reviewHeader"><div><small>Средняя оценка</small><h1>${averageRating(rows)} / 5</h1><small>Всего отзывов · ${rows.length}</small></div>
      <div>${[5, 4, 3, 2, 1]
        .map((n) => {
          const count = rows.filter((v) => v.rating === n).length;
          return `<div class="row distribution">${n} ★<div class="grow"><div style="width:${(count * 100) / (rows.length || 1)}%"></div></div>${count}</div>`;
        })
        .join('')}</div></div>
      <div class="panel list">${rows.map((v) => btn('visit', `<div class="grow"><strong>${esc(v.name)}</strong><small>${shortDate(v.date)} · ${esc(v.service)} · ${esc(v.staff)}</small>${v.feedback ? `<p>${esc(v.feedback)}</p>` : ''}</div>${stars(v)}${icon('next', 16)}`, 'listRow', v.id)).join('') || empty('После посещения клиент сможет оценить визит в Telegram. Отзыв по телефону можно внести в записи.')}</div></div>`;
  }
  function messagePreview(index) {
    const msg = db.deliveries[index],
      c = customer(msg.clientId),
      v = visitById(msg.visitId);
    const title = esc(db.settings.title);
    const body =
      msg.kind === 'BIRTHDAY'
        ? `С днём рождения! 🌙 Команда «${title}» желает вам радости и времени для себя.`
        : msg.kind === 'RETURN'
          ? `Будем рады снова видеть вас в «${title}»! Выбрать удобную дату и мастера можно через /book.`
          : `Как прошёл визит в «${title}»?<br>${esc(v.service)} · ${shortDate(v.date)}<br>Оцените от 1 до 5.`;
    openSheet(
      campaigns[msg.kind],
      `<div class="stack"><div class="row">${avatar(c.name, c.id - 1)}<div><h3>${esc(c.name)}</h3><small>Демо · сообщение в Telegram</small></div></div>
    <div class="notice"><h3>${title}</h3>${body}<small>Отключить сообщения — /stopcrm</small></div>
    ${
      msg.kind === 'REVIEW'
        ? v.rating
          ? stars(v)
          : `<form data-id="${v.id}" data-form="reviews" class="stack">
       ${scorePicker()}${area('Комментарий от лица клиента', 'comment', '', 800)}${submit('Оставить тестовый отзыв')}</form>`
        : ''
    }
    ${btn('client', 'Перейти в карточку клиента', 'soft', c.id)}</div>`,
    );
  }
  function automation(all) {
    const s = db.crm;
    const rules = [
      ['review', 'star', 'Запрос отзыва', 'В течение 48 часов после окончания визита, когда посещение отмечено.'],
      [
        'invite',
        'refresh',
        'Повторный визит',
        `Через ${s.after} дн. после последнего посещения, если нет новой записи или заявки.`,
      ],
      [
        'birthday',
        'reward',
        'День рождения',
        'Ежегодно в день рождения. Для 29 февраля в обычный год — 28 февраля.',
      ],
    ];
    return `<div class="stack">
      <div class="notice row"><div class="grow"><h3>Сообщения в Telegram</h3><small>Согласие дали ${all.filter((p) => p.c.consent && p.c.telegram).length} из ${all.length} клиентов. Отправка с 10:00 до 20:00 по времени студии. ${demo ? 'Демо работает без отправки сообщений.' : 'Отключить сообщения можно командой /stopcrm.'}</small></div></div>
      <div class="crmRules">${rules.map(([key, ico, title, text]) => btn('crmSettings', `<div class="row">${icon(ico)}<span class="tag ${s[key] ? 'c2' : 'neutral'}">${s[key] ? 'Включено' : 'Выключено'}</span></div><h3>${title}</h3><p>${text}</p>`, 'panel stack')).join('')}</div>
      <div class="row crmLog"><h3 class="grow">${demo ? 'Примеры сообщений' : 'Журнал сообщений'}</h3>${demo ? btn('simulate', 'Запустить симуляцию', 'primary') : ''}</div>
      <div class="panel list">${
        db.deliveries
          .map((d, i) => {
            const c = customer(d.clientId);
            const when = d.sentAt
              ? new Date(d.sentAt).toLocaleString('ru', {
                  timeZone: db.zone,
                  dateStyle: 'short',
                  timeStyle: 'short',
                })
              : '';
            return btn(
              demo ? 'messagePreview' : 'client',
              `<div class="grow"><strong>${esc(c?.name)}</strong><small>${campaigns[d.kind]} · ${when || 'Попыток · ' + d.attempts}</small></div><span class="tag ${d.sentAt ? 'c2' : 'c4'}">${d.sentAt ? (demo ? 'Демо' : 'Отправлено') : d.attempts >= 3 ? 'Ошибка' : 'Не доставлено'}</span>${icon('next', 16)}`,
              'listRow',
              demo ? i : d.clientId,
            );
          })
          .join('') ||
        empty(
          demo
            ? 'Запусти симуляцию, чтобы увидеть, кому бот предложит повторный визит или отправит поздравление.'
            : 'Здесь появятся последние 100 сообщений.',
        )
      }</div></div>`;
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
  const desk = () =>
    window.teamDesk({
      db,
      list: period(),
      tab: teamTab,
      demo,
      esc,
      icon,
      btn,
      avatar,
      rub,
      time,
      minutes,
      fmt,
      shortDate,
      empty,
      toolbar,
      openSheet,
      line,
      field,
      select,
      op,
      submit,
      save,
      kinds,
    });
  function render() {
    const scroll = $('.board')?.scrollLeft || 0;
    header();
    const pages = {
      calendar,
      chart: calendar,
      queue: queueView,
      business: () => desk().render(),
      team,
      service: services,
      ai,
      inbox: () =>
        `<div class="panel list">${pending().map(visitRow).join('') || empty('Все заявки обработаны')}</div>`,
      clients: crmPage,
    };
    $('#body').innerHTML = pages[page]();
    if ($('.board')) $('.board').scrollLeft = scroll;
    document.title = sections()[page] + ' · Luna AI';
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
      ...(v.redeemed ? [['Бонусы', v.redeemed]] : []),
      ...(v.discount ? [['Скидка', rub(v.discount)]] : []),
      ...(confirmed(v)
        ? [
            ['К оплате', rub(due(v))],
            ['Получено', rub(paid(v))],
          ]
        : []),
    ]
      .map(([k, x]) => `<div>${k}<strong>${esc(x)}</strong></div>`)
      .join('')}</div>
    ${visitCrm(v)}
    ${v.attended !== false && !v.replacedBy && (confirmed(v) || paid(v) > 0) ? btn('payment', icon('rub', 16) + 'Оплата и скидка', 'soft', v.id) : ''}
    ${v.originalId ? btn('visit', 'Исходная запись № ' + v.originalId, 'soft', v.originalId) : ''}
    ${v.replacedBy ? btn('visit', 'Новая запись № ' + v.replacedBy, 'soft', v.replacedBy) : ''}
    ${v.pendingDelivery ? '<p>Уведомление в очереди отправки.</p>' : ''}
    ${active ? `<p>${notificationText(v.clientId)}</p>` : ''}
    <div class="error" role="alert"></div>${active}</div>`,
    );
  }
  function client(id) {
    const p = people.get(Number(id)),
      c = p.c;
    const next = p.rows.findLast((r) => confirmed(r.v) && future(r.v))?.v;
    const receipts = p.rows
      .filter((r) => !r.v.replacedBy)
      .flatMap((r) => ledger(r.v))
      .sort((a, b) => b.id - a.id);
    const movements = p.rows.filter((r) => r.spent || r.earned);
    openSheet(
      'Карточка клиента',
      `<div class="stack">
      <div class="row">${avatar(c.name, c.id - 1)}<div class="grow"><h3>${esc(c.name)}</h3><small>${esc(c.phone || 'Телефон не указан')}</small></div>${segmentTag(p)}</div>
      <div class="crmAccount">
        <div class="row"><div class="grow"><small>Бонусный баланс</small><h1>${p.points.toLocaleString('ru')}</h1></div>${icon('reward', 36)}</div>
        <div class="pair"><div><small>За завершённые визиты</small><h3>${rub(p.total)}</h3></div><div><small>Средний чек</small><h3>${p.count ? rub(p.average) : '—'}</h3></div>
        <div><small>Посещений</small><h3>${p.count}</h3></div><div><small>Средний интервал</small><h3>${p.gap == null ? '—' : p.gap + ' дн.'}</h3></div></div>
        <small>${p.last ? 'Последний визит · ' + shortDate(p.last) : 'Завершённых визитов пока нет'}${p.points < 0 ? ' · Возврат уменьшил бонусы. Новые начисления погасят разницу.' : ''}</small>
      </div>
      ${
        p.rows.some(({ v }) => confirmed(v) && v.attended == null && v.date + end(v) <= db.today + db.now)
          ? `<div class="notice"><h3>Посещение не отмечено</h3>${p.rows
              .filter(({ v }) => confirmed(v) && v.attended == null && v.date + end(v) <= db.today + db.now)
              .map(({ v }) => btn('visit', shortDate(v.date) + ' · ' + v.time + icon('next', 15), 'listRow', v.id))
              .join('')}</div>`
          : ''
      }
      ${btn('fromClient', icon('plus') + 'Новая запись', 'primary', id)}
      <div class="pair">${btn('profile', 'Изменить данные', 'soft', id)}${c.phone ? btn('newWait', 'В лист ожидания', 'soft', id) : ''}</div>
      <div class="summary crmBio">${line('Связь', c.telegram ? 'Telegram' : 'Телефон')}${line('День рождения', birthdayText(c) || 'Не указан')}${line('Сообщения студии', c.telegram && c.consent ? 'Есть согласие' : 'Отключены')}
      ${next ? line('Следующий визит', fmt(next.date) + ' · ' + next.time) : ''}
      ${c.preferences ? line('Предпочтения', c.preferences) : ''}${c.notes ? line('Заметки', c.notes) : ''}</div>
      <details class="crmDetails"><summary>Оплаты и возвраты · ${rub(sum(receipts, (r) => r.amount))}</summary>
      <small>Все операции, включая предоплаты. Средний чек рассчитан по состоявшимся визитам.</small>
      ${receipts.map((r) => btn('visit', `<div class="grow">${shortDate(r.date)}<small>${methods[r.method]} · № ${r.visitId}</small></div><strong>${rub(r.amount)}</strong>`, 'listRow', r.visitId)).join('') || empty('Платежей пока нет.')}</details>
      <details class="crmDetails"><summary>История бонусов · ${p.points}</summary><small>Начисления учитывают возвраты. При отмене списанные бонусы возвращаются.</small>
      ${movements.map(({ v, earned, spent }) => btn('visit', `<div class="grow">${shortDate(v.date)}<small>${esc(v.service)}</small></div><strong>${earned ? '+' + earned : ''} ${spent ? '−' + spent : ''}</strong>`, 'listRow', v.id)).join('') || empty('Бонусных операций пока нет.')}</details>
      <h3>История записей</h3><div class="list">${p.rows.map(({ v, net }) => `<div class="crmVisit">${visitRow(v)}${v.attended ? `<div class="row"><small class="grow">Оплачено · ${rub(net)}</small>${v.rating ? stars(v) : ''}</div>` : ''}</div>`).join('') || empty('Записей пока нет')}</div>
      </div>`,
    );
  }
  function editStaff(name) {
    const p = staffByName(name) || { name: '', active: true, week: Array(7).fill('10:00-21:00') };
    openSheet(
      name ? 'График мастера' : 'Новый мастер',
      `<form class="stack" data-form="staff">
    ${field('Имя мастера', 'name', p.name, 'text', name ? 'readonly' : 'maxlength="60"')}
    ${check('Доступен для записи', 'active', p.active)}
    ${name ? rulesFor(name) : ''}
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
            ? 'Сначала добавьте клиента в разделе «Клиенты».'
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
            'Клиент',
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
    <p id="contactNote">Запись сразу подтвердится. ${old || c ? notificationText(old?.clientId || c.id) : ''}</p>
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
      const windows = workDay(staffByName(staff), date, db.rules);
      const free = (t) =>
        windows.fits(t, length) &&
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
      const starts = new Set(range(22).map((i) => 600 + i * 30));
      windows.free.forEach(([t]) => starts.add(t));
      db.visits
        .filter((v) => v.date === date && confirmed(v) && (!v.staff || v.staff === staff))
        .forEach((v) => starts.add(minutes(end(v))));
      const options = [...starts].sort((a, b) => a - b).filter(free);
      if (!hour && !old && !free(minutes(el.time.value)) && options.length) el.time.value = time(options[0]);
      $('#slots').innerHTML =
        `<small>${work === '-' ? 'Выходной' : work + ' · ' + length + ' мин'} · ${options.length ? 'Свободное время' : 'Нет свободного времени'}</small>
      <div class="slots">${options.map((t) => btn('time', time(t), 'soft', time(t))).join('')}</div>`;
    }
    form.onchange = (e) => {
      if (e.target.name === 'clientId') {
        const x = db.clients.find((c) => c.id == el.clientId.value);
        el.name.value = x.name;
        el.phone.value = x.phone;
        $('#contactNote').textContent = 'Запись сразу подтвердится. ' + notificationText(x.id);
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
      if (demo) info = demo.save(path, payload) || info;
      else {
        const response = await request('/api/' + path, payload);
        if (path === 'waitlist') info = (await response.json()).message;
      }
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
      case 'rates':
      case 'expenses':
      case 'accounts':
        return desk().form(f.dataset.form, obj);
      case 'crm':
        return save(
          'crm',
          {
            earn: +obj.earn,
            spend: +obj.spend,
            after: +obj.after,
            inactive: +obj.inactive,
            review: data.has('review'),
            invite: data.has('invite'),
            birthday: data.has('birthday'),
          },
          'Настройки сохранены',
        );
      case 'reviews':
        return save('reviews', { id, score: +obj.score, comment: obj.comment }, 'Отзыв сохранён');
      case 'clients':
        return save(
          'clients',
          {
            id,
            ...obj,
            birthday: obj.birthday.split('.').reverse().join('-'),
            consent: data.has('consent'),
            crmVersion: customer(id)?.crmVersion || 0,
          },
          'Карточка сохранена',
        );
      case 'rules':
        return save('rules', obj, 'Изменение внесено в график');
      case 'reminders':
        return save('reminders', { minutes: +obj.minutes }, 'Напоминания обновлены');
      case 'waitlist':
        return save(
          'waitlist',
          {
            ...obj,
            clientId: +obj.clientId,
            staff: obj.staff === '*' ? null : obj.staff,
            consent: data.has('consent'),
          },
          'Клиент в листе ожидания',
        );
      case 'payments': {
        const v = visitById(id);
        return save(
          'payments',
          {
            id,
            price: +obj.price,
            oldPrice: v.finalPrice ?? v.price ?? null,
            oldDiscount: v.discount || 0,
            redeemed: +obj.redeemed,
            oldRedeemed: v.redeemed || 0,
            discount: +obj.discount,
            lastPayment: ledger(v).at(-1)?.id || 0,
            amount: obj.operation === 'terms' ? 0 : (obj.operation === 'refund' ? -1 : 1) * Number(obj.amount),
            method: obj.method,
          },
          'Расчёты сохранены',
        );
      }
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
    if (demo && !saving && e.target.id === 'demoRole') {
      demo.switchUser(e.target.value);
      const role = demo.get().me.role;
      page = role === 'MANAGER' ? 'calendar' : 'business';
      mode = role === 'OWNER' ? 'week' : 'day';
      teamTab = 'overview';
      crmTab = 'base';
      segment = 'all';
      filter = query = '';
      day = null;
      document.body.classList.remove('menuOpen');
      window.scrollTo(0, 0);
      return refresh();
    }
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
      case 'teamTabs':
        teamTab = id;
        return render();
      case 'payDetail':
      case 'ownVisit':
      case 'editRate':
      case 'setRate':
      case 'addExpense':
      case 'voidExpense':
      case 'addAccount':
      case 'newPassword':
      case 'enable':
      case 'disable':
      case 'confirmTeam':
        return desk().action(act, id);
      case 'segment':
        segment = id;
        return render();
      case 'crmTab':
        crmTab = id;
        return render();
      case 'crmSettings':
        return crmSettings();
      case 'review':
        return reviewForm(id);
      case 'messagePreview':
        if (demo) return messagePreview(id);
        break;
      case 'simulate':
        if (demo) return save('simulate', {}, 'Симуляция выполнена');
        break;
      case 'attendance':
      case 'missed': {
        const v = master() ? db.business.lines.find((x) => x.id == id) : visitById(id);
        const came = act === 'attendance';
        openSheet(
          came ? 'Подтвердить посещение?' : 'Отметить неявку?',
          `<div class="stack">
          <div><h3>${esc(v.name || v.firstName)}</h3><small>${esc(v.service)} · ${fmt(v.date)} в ${v.time}</small></div>
          <p>${came ? 'Визит войдёт в статистику и бонусную программу.' : 'Визит будет исключён из расчёта посещений. Списанные бонусы вернутся.'} Изменить эту отметку из панели нельзя.</p>
          <div class="error" role="alert"></div>${btn(came ? 'finish' : 'noShow', 'Подтвердить', came ? 'primary' : 'danger', id)}</div>`,
        );
        return;
      }
      case 'finish':
      case 'noShow':
        return save(
          'attendance',
          { id: +id, attended: act === 'finish' },
          act === 'finish' ? 'Посещение отмечено' : 'Неявка отмечена',
        );
      case 'profile':
        return profile(id);
      case 'newWait':
        return newWait(id);
      case 'waitDetail':
        return waitDetail(id);
      case 'take':
      case 'skip':
      case 'stop': {
        const w = db.waitlist.find((w) => w.id == id);
        return save(
          'waitlist',
          { id: w.id, sourceId: w.sourceId, action: act, consent: false },
          'Лист ожидания обновлён',
        );
      }
      case 'payment':
        return payment(visitById(id));
      case 'reminder':
        return reminder();
      case 'lead':
        dialog.querySelector('[name=minutes]').value = id;
        return;
      case 'addRule':
        return editRule(id);
      case 'removeRule':
        return save('rules', { id: +id }, 'График обновлён');
      case 'menu':
        return document.body.classList.toggle('menuOpen');
      case 'close':
        return dialog.close();
      case 'nav':
        document.body.classList.remove('menuOpen');
        if (!(id in sections())) return;
        if (id === 'business' || page === 'business') {
          teamTab = 'overview';
          mode = id === 'business' && owner() ? 'week' : 'day';
          filter = '';
          day = db.today;
        }
        page = id;
        segment = 'all';
        crmTab = 'base';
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
        if (!owner()) return toast('Изменение графика доступно владельцу.');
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
        <p>${notificationText(v.clientId)}</p>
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
        segment = 'all';
        crmTab = 'base';
        query = '';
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
  if (!demo) {
    // Background state polling also touches the HTTP session. Expire an unattended screen independently.
    const limit = 30 * 60 * 1000;
    let lastAction = Date.now(),
      locked = false;
    function expire() {
      if (locked) return true;
      if (Date.now() - lastAction < limit) return false;
      locked = true;
      ++generation;
      document.body.replaceChildren();
      const redirect = () => location.replace('/signin.html');
      setTimeout(redirect, 2500);
      request('/logout', {}).then(redirect, redirect);
      return true;
    }
    for (const event of ['keydown', 'pointerdown', 'wheel', 'input']) {
      document.addEventListener(
        event,
        () => {
          if (!expire()) lastAction = Date.now();
        },
        { capture: true, passive: true },
      );
    }
    document.addEventListener('visibilitychange', expire);
    window.addEventListener('pageshow', (event) => {
      if (event.persisted) location.reload();
    });
    setInterval(expire, 1000);
    setInterval(() => {
      if (
        !expire() &&
        !document.hidden &&
        !saving &&
        !dialog.open &&
        page !== 'ai' &&
        !document.activeElement.matches('input, select, textarea')
      )
        refresh(true);
    }, 45000);
  }
})();
