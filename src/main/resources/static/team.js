'use strict';
window.teamRoles = { OWNER: 'Владелец', MANAGER: 'Администратор', MASTER: 'Мастер' };
const spendingLabels = {
  RENT: 'Аренда',
  SUPPLIES: 'Материалы',
  TAX: 'Налоги и взносы',
  MARKETING: 'Реклама',
  UTILITIES: 'Связь и коммунальные услуги',
  OTHER: 'Другое',
};

// Amounts in whole roubles. Payouts are already priced by the server at the visit date.
window.teamReport = (business, staff, list) => {
  const dates = new Set(list);
  const appointments = business.lines
    .filter((v) => dates.has(v.date))
    .sort((a, b) => (a.date + a.time).localeCompare(b.date + b.time));
  const done = appointments.filter((v) => v.attended);
  const sum = (rows, f) => rows.reduce((n, r) => n + f(r), 0);
  const costs = (business.expenses || [])
    .filter((x) => dates.has(x.incurred))
    .sort((a, b) => b.incurred.localeCompare(a.incurred) || b.id - a.id);
  const out = sum(costs, (x) => (x.voided ? 0 : x.amount));
  const net = sum(done, (v) => v.net);
  const payroll = sum(done, (v) => v.payout ?? 0);
  const missing = done.filter((v) => v.payout == null).length;
  const profit = missing ? null : net - out - payroll;
  const groups = [...new Set([...staff.map((p) => p.name), ...done.map((v) => v.staff)])]
    .map((name, index) => {
      const rows = done.filter((v) => v.staff === name);
      const scores = rows.filter((v) => v.rating);
      return {
        name,
        index,
        rows,
        count: scores.length,
        rating: scores.length ? sum(scores, (v) => v.rating) / scores.length : null,
        net: sum(rows, (v) => v.net),
        payout: rows.some((v) => v.payout == null) ? null : sum(rows, (v) => v.payout),
      };
    })
    .sort((a, b) => (b.rating || 0) - (a.rating || 0) || b.count - a.count || b.net - a.net);
  return { appointments, done, groups, net, costs, out, payroll, missing, profit };
};

window.teamDesk = ({
  db,
  list,
  tab,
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
}) => {
  const b = db.business;
  const personal = db.me.role === 'MASTER';
  const model = teamReport(b, db.staff, list);
  const rating = (value) => (value == null ? '—' : value.toFixed(1).replace('.', ','));
  const amount = (n) => (n == null ? 'Нет ставки' : rub(n));
  const name = (n) => esc(n || 'Без мастера');
  const calc = (n, p) => rub(n) + ' + ' + p + '%';
  const terms = (staff, asOf = db.today) =>
    b.rates
      .filter((r) => r.staff === staff && r.effective <= asOf)
      .sort((a, b) => b.effective.localeCompare(a.effective))[0];
  const price = (r) => (r ? calc(r.fixedRub, r.percentValue) : 'Ставка не задана');
  const tag = (text, cls = 'neutral') => `<span class="tag ${cls}">${text}</span>`;
  const card = (ic, title, value, note, color) =>
    `<div class="panel payKpi c${color}"><div class="row">${icon(ic, 17)}${title}</div><strong>${value}</strong><small>${note}</small></div>`;
  const pending = model.appointments.filter(
    (v) => v.attended == null && v.date + time(minutes(v.time) + v.minutes) <= db.today + db.now,
  );
  const warnings =
    () => `${model.missing ? `<div class="notice">Нет ставки для визитов · ${model.missing}. ${personal ? 'Уточните условия у владельца.' : 'Укажите ставку на дату каждого визита. До этого итоговая прибыль скрыта.'}</div>` : ''}
  ${pending.length ? `<details class="crmDetails"><summary>Посещение не отмечено · ${pending.length}</summary><small>Эти записи пока не входят в расчёт.</small>${pending.map(appointment).join('')}</details>` : ''}`;
  function appointment(v) {
    const label = v.attended
      ? amount(v.payout)
      : v.attended === false
        ? 'Неявка'
        : v.date + time(minutes(v.time) + v.minutes) <= db.today + db.now
          ? 'Отметить'
          : 'Запись';
    return btn(
      personal ? 'ownVisit' : 'visit',
      `<div><strong>${v.time} · ${fmt(v.date, { day: 'numeric', month: 'short' })}</strong><small>${v.minutes} мин</small></div>
   <div class="grow"><strong>${esc(v.firstName)}</strong><small>${esc(v.service)}${!personal ? ' · ' + name(v.staff) : ''}</small></div>
   ${v.rating ? `<span class="gold">★ ${v.rating}</span>` : ''}${tag(label, v.attended ? 'c2' : 'c0')}${icon('next', 15)}`,
      'listRow',
      v.id,
    );
  }
  function overview() {
    const { net, out, payroll, profit, groups, done, missing } = model;
    const paidTotal = payroll + out;
    const base = Math.max(1, paidTotal, net);
    const pct = (x) => ((x * 100) / base).toFixed(2) + '%';
    const peak = Math.max(1, ...groups.map((g) => g.payout || 0));
    return `<div class="payGrid">
    ${card('rub', 'За визиты', rub(net), 'Посещений · ' + done.length, 0)}
    ${card('team', 'Начислено', rub(payroll), missing ? 'Частичный расчёт' : 'Оплата труда', 1)}
    ${card('expense', 'Расходы', rub(out), 'Без оплаты труда', 4)}
    ${card('chart', 'Чистая прибыль', profit == null ? '—' : rub(profit), profit == null || !net ? 'По внесённым данным' : 'Рентабельность · ' + Math.round((100 * profit) / net) + '%', profit < 0 ? 3 : 2)}
   </div>${warnings()}
   <div class="teamSplit">
   <section class="panel boardPay"><div class="row"><h3 class="grow">Рейтинг мастеров</h3>${btn('teamTabs', 'Ставки ' + icon('arrow', 15), 'soft', 'rates')}</div>
   <div class="rankLine rankHead"><span>Мастер</span><span>Оценка</span><span>Визиты</span><span>Начислено</span></div>
   ${
     groups
       .map((g, i) =>
         btn(
           'payDetail',
           `<div class="row"><span class="rankNum">${i + 1}</span>${avatar(g.name || '?', g.index)}<div class="grow"><strong>${name(g.name)}</strong><small>${rub(g.net)}</small></div></div>
      <div><span class="gold">★</span> ${rating(g.rating)}<small>Оценок · ${g.count}</small></div>
      <span>${g.rows.length}</span><div class="payBar c${g.index % 5}">${amount(g.payout)}<div><i style="width:${(100 * (g.payout || 0)) / peak}%"></i></div></div>`,
           'rankLine',
           i,
         ),
       )
       .join('') || empty('Добавьте мастера в разделе «Мастера».')
   }
   </section>
   <section class="panel payMix"><h3>Структура затрат</h3>
     <div class="payDonut" style="--rest:${profit == null || !net ? '#33374a' : '#45d7ba'};--salary:${pct(payroll)};--cost:${pct(paidTotal)}"><div><small>Всего затрат</small><strong>${rub(paidTotal)}</strong></div></div>
     ${[
       ['Оплата труда', payroll, 1],
       ['Расходы', out, 4],
       [profit < 0 ? 'Убыток' : 'Прибыль', profit, profit < 0 ? 3 : 2],
     ]
       .map(
         ([t, n, c]) =>
           `<div class="row c${c}"><i></i><span class="grow">${t}</span><strong>${n == null ? '—' : rub(n)}</strong></div>`,
       )
       .join('')}
   </section></div>
   <p>Расчёт по датам состоявшихся визитов. Из оплат вычтены возвраты, начисления мастерам и внесённые расходы, включая указанные налоги. В «Аналитике» поступления отражаются по датам операций.</p>`;
  }
  function details(index) {
    const g = model.groups[index];
    openSheet(
      g.name || 'Без мастера',
      `<div class="stack">
   <div class="summary">${line('Визиты', g.rows.length)}${line('Получено за визиты', rub(g.net))}${line('Средняя оценка', rating(g.rating))}${line('Начислено', amount(g.payout))}</div>
   ${g.name ? btn('setRate', 'Изменить ставку', 'soft', g.name) : ''}
   <h3>Начисления за период</h3><div class="list">${g.rows.map((v) => btn('visit', `<div class="grow"><strong>${shortDate(v.date)} · ${v.time}</strong><small>${esc(v.service)}</small><small>${v.payout == null ? 'Ставка не задана' : calc(v.fixedRub, v.percentValue) + ' от ' + rub(v.net)}</small></div><strong>${amount(v.payout)}</strong>`, 'listRow', v.id)).join('') || empty('Завершённых визитов пока нет.')}</div></div>`,
    );
  }
  function rates() {
    return `<div class="notice">Ставка за визит плюс процент от оплаты<small>Для каждого посещения действует ставка на дату визита. Возвраты уменьшают процентную часть. Результат округляется до целого рубля.</small></div>
   <div class="panel list">${db.staff.map((s, i) => btn('setRate', `${avatar(s.name, i)}<div class="grow"><strong>${name(s.name)}</strong><small>${s.active ? 'Активен' : 'Запись отключена'}</small></div><strong>${price(terms(s.name))}</strong>${icon('next', 16)}`, 'listRow', s.name)).join('') || empty('Мастеров пока нет.')}</div>
   <h3>История ставок</h3><div class="panel list">${
     [...b.rates]
       .sort((a, b) => b.effective.localeCompare(a.effective))
       .map((r) =>
         btn(
           'editRate',
           `<div class="grow">${name(r.staff)}<small>С ${shortDate(r.effective)}</small></div>${price(r)}${icon('next', 16)}`,
           'listRow',
           r.id,
         ),
       )
       .join('') || empty('Ставки ещё не назначены.')
   }</div>`;
  }
  function rateForm(staff, rate) {
    const current = rate || terms(staff);
    openSheet(
      'Ставка мастера',
      `<form class="stack" data-form="rates"><h3>${name(staff)}</h3>
   <input type="hidden" name="staff" value="${name(staff)}">
   ${field('Действует с', 'effective', rate?.effective || db.today, 'date', 'min="1900-01-01" max="9999-12-31"')}
   <div class="pair">${field('За визит, ₽', 'fixedRub', current?.fixedRub ?? 0, 'number', 'min="0" max="10000000"')}${field('От оплаты, %', 'percentValue', current?.percentValue ?? 0, 'number', 'min="0" max="100"')}</div>
   <p>Для одной фиксированной ставки или одного процента оставьте ноль во втором поле. Ставка с той же датой заменит прежнюю и пересчитает начисления до следующей ставки.</p>${submit('Сохранить ставку')}</form>`,
    );
  }
  function costs() {
    return `<div class="panel list"><div class="row expenseTotal"><h3 class="grow">Расходы за период</h3><h2>${rub(model.out)}</h2></div>
   ${
     model.costs
       .map(
         (
           x,
         ) => `<div class="listRow"><div class="grow"><strong>${spendingLabels[x.category]}</strong><small>${shortDate(x.incurred)} · № ${x.id} ${esc(x.memo)}</small></div>
    <strong>${rub(x.amount)}</strong>${x.voided ? tag('Аннулирован') : btn('voidExpense', 'Аннулировать', 'soft', x.id)}</div>`,
       )
       .join('') || empty('За этот период расходы не внесены.')
   }</div>
    <p>Аннулированные операции остаются в истории. Вносите только фактические расходы студии. Оплата труда мастеров учитывается отдельно.</p>`;
  }
  function costForm() {
    openSheet(
      'Новый расход',
      `<form class="stack" data-form="expenses">
     ${select(
       'Категория',
       'category',
       Object.entries(spendingLabels)
         .map(([k, v]) => op(k, v))
         .join(''),
     )}
     ${field('Сумма, ₽', 'amount', '', 'number', 'min="1" max="100000000"')}
     ${field('Дата расхода', 'incurred', db.today, 'date', `min="1900-01-01" max="${db.today}"`)}
     <label>Комментарий<input name="memo" maxlength="180"></label>
     <p>Внесите расход в рублях. Не включайте рассчитанную зарплату повторно.</p>${submit('Добавить расход')}</form>`,
    );
  }
  function access() {
    return `<div class="row"><h3 class="grow">Учётные записи</h3>${btn('addAccount', icon('plus') + 'Новый доступ', 'soft')}</div>
     <div class="panel list">${
       b.accounts
         .map(
           (a) => `<div class="listRow userLine">${avatar(a.login, a.role === 'MASTER' ? 1 : 0)}
       <div class="grow"><strong>${esc(a.login)}</strong><small>${teamRoles[a.role]}${a.staff ? ' · ' + name(a.staff) : ''}</small></div>
       ${tag(a.enabled ? 'Активен' : 'Отключён', a.enabled ? 'c2' : 'neutral')}
       ${demo ? '' : btn('newPassword', 'Сменить пароль', 'soft', a.login)}
       ${btn(a.enabled ? 'disable' : 'enable', a.enabled ? 'Отключить' : 'Включить', 'soft', a.login)}</div>`,
         )
         .join('') || empty('Здесь появятся сотрудники с доступом к панели.')
     }</div>
     <p>Администратор работает с календарём, заявками, клиентами и оплатами. Мастер видит только свои записи, оценки и начисления. Смена пароля или отключение доступа завершает сессии сотрудника при следующем запросе.</p>`;
  }
  function accountForm(login) {
    const free = db.staff.filter((s) => s.active && !b.accounts.some((a) => a.staff === s.name));
    openSheet(
      login ? 'Сменить пароль' : 'Новый доступ',
      `<form class="stack" data-form="accounts">
    <input type="hidden" name="action" value="${login ? 'reset' : 'create'}">
    ${field('Логин', 'login', login || '', 'text', `autocomplete="off" minlength="3" maxlength="40" pattern="[a-z][a-z0-9._\\-]{2,39}" ${login ? 'readonly' : ''}`)}
    ${
      login
        ? ''
        : `<small>От 3 до 40 символов. Начните со строчной латинской буквы. Допустимы цифры, точка, дефис и подчёркивание.</small>
       ${select('Роль', 'role', op('MANAGER', teamRoles.MANAGER) + (free.length ? op('MASTER', teamRoles.MASTER) : ''))}
       ${free.length ? select('Мастер', 'staff', free.map((s) => op(s.name, s.name)).join('')) : '<p>Для нового кабинета мастера сначала добавьте специалиста без учётной записи.</p>'}`
    }
    ${demo ? '<p>В демонстрации пароль не требуется.</p>' : field('Новый пароль', 'password', '', 'password', 'minlength="14" autocomplete="new-password"') + '<small>Минимум 14 символов, максимум 72 байта в UTF-8.</small>'}
    ${submit(login ? 'Сменить пароль' : 'Создать доступ')}</form>`,
    );
    const el = document.querySelector('[data-form="accounts"]').elements;
    if (el.staff) {
      el.role.onchange = () => {
        el.staff.disabled = el.staff.parentElement.hidden = el.role.value !== 'MASTER';
      };
      el.role.onchange();
    }
  }
  function journal() {
    const when = new Intl.DateTimeFormat('ru', { timeZone: db.zone, dateStyle: 'short', timeStyle: 'medium' });
    return `<div><h3>Действия сотрудников</h3><small>Последние 200 изменений · ${esc(db.zone)}</small></div>
     <div class="panel list">${
       b.events
         .slice(0, 200)
         .map(
           (
             x,
           ) => `<div class="listRow logLine"><div><strong>${esc(x.actor)}</strong><small>${teamRoles[x.positionName] || esc(x.positionName)}</small></div>
      <div class="grow"><strong>${esc(x.operation)}</strong><small>${esc(x.subject)}</small></div><small>${when.format(new Date(x.occurred))}</small></div>`,
         )
         .join('') || empty('Пока изменений нет.')
     }</div>`;
  }
  function master() {
    const g = model.groups[0];
    return `<section class="panel row myName">${avatar(g.name, 1)}<div class="grow"><h2>${name(g.name)}</h2><small>Мастер · ${esc(db.settings.title)}</small></div><div><small>Сегодня за визит</small><strong>${price(terms(g.name))}</strong></div></section>
    <div class="payGrid">
    ${card('calendar', 'Визиты', g.rows.length, 'Записей · ' + model.appointments.length, 0)}
    ${card('rub', 'Начислено', amount(g.payout), 'За выбранный период', 1)}
    ${card('star', 'Моя оценка', rating(g.rating), 'Оценок · ' + g.count, 4)}
    ${card('chart', 'За визиты', rub(g.net), 'За вычетом возвратов', 2)}
    </div>
    ${model.missing ? '<div class="notice">Ставка задана не для всех посещений. Уточните условия у владельца.</div>' : ''}
    <h3>Моё расписание</h3>
    ${list
      .map((d) => {
        const w = workDay(db.staff[0], d, db.rules);
        const visits = model.appointments.filter((v) => v.date === d);
        return `<section class="panel list"><div class="row expenseTotal"><h3 class="grow">${fmt(d, { weekday: 'short', day: 'numeric', month: 'long' })}</h3>${tag(w.shift === '-' ? kinds[w.closed] || 'Выходной' : esc(w.shift), w.shift === '-' ? 'neutral' : 'c0')}</div>
       ${w.shift === '-' ? '' : w.breaks.map((br) => `<small class="shiftHint">${kinds[br.kind]} · ${time(br.from)}–${time(br.to)}</small>`).join('')}
       ${visits.map(appointment).join('') || (!w.free.length ? '' : '<small class="shiftHint">Нет подтверждённых записей</small>')}</section>`;
      })
      .join('')}`;
  }
  function ownVisit(id) {
    const v = model.appointments.find((x) => x.id == id);
    openSheet(
      v.firstName,
      `<div class="stack"><h3>${esc(v.service)}</h3><div class="summary">
     ${line('Дата', shortDate(v.date))}${line('Время', v.time + '–' + time(minutes(v.time) + v.minutes))}
     ${line('Ставка', v.fixedRub == null ? 'Не задана' : calc(v.fixedRub, v.percentValue))}
     ${v.attended ? line('За визит', rub(v.net)) + line('Начислено', amount(v.payout)) + line('Оценка', rating(v.rating)) : ''}</div>
     ${pending.includes(v) ? btn('attendance', 'Визит состоялся', 'primary', id) + btn('missed', 'Неявка', 'soft', id) : tag(v.attended ? 'Визит состоялся' : v.attended === false ? 'Неявка' : 'Запись подтверждена', 'c0')}
     </div>`,
    );
  }
  function render() {
    const tabs = { overview: 'Обзор', rates: 'Ставки', costs: 'Расходы', access: 'Доступ', journal: 'Журнал' };
    const views = { overview, rates, costs, access, journal };
    return `<div class="stack teamDesk">${
      personal
        ? ''
        : `<div class="seg teamTabs">${Object.entries(tabs)
            .map(([key, label]) => btn('teamTabs', label, tab === key ? 'active' : '', key))
            .join('')}</div>`
    }
    ${personal || ['overview', 'costs'].includes(tab) ? toolbar(list) : ''}
    ${personal ? master() : views[tab]()}</div>`;
  }
  function action(act, id) {
    switch (act) {
      case 'payDetail':
        return details(+id);
      case 'ownVisit':
        return ownVisit(id);
      case 'setRate':
        return rateForm(id);
      case 'editRate': {
        const r = b.rates.find((x) => x.id == id);
        return rateForm(r.staff, r);
      }
      case 'addExpense':
        return costForm();
      case 'addAccount':
        return accountForm();
      case 'newPassword':
        return accountForm(id);
      case 'voidExpense':
      case 'disable':
      case 'enable': {
        const expense = act === 'voidExpense';
        const title = expense ? 'Аннулировать расход' : act === 'enable' ? 'Включить доступ' : 'Отключить доступ';
        const text = expense ? '№ ' + id + ' · ' + rub(b.expenses.find((x) => x.id == id).amount) : esc(id);
        return openSheet(
          title + '?',
          `<div class="stack"><h3>${text}</h3><div role="alert" class="error"></div>${btn('confirmTeam', title, act === 'enable' ? 'primary' : 'danger', act + ':' + id)}</div>`,
        );
      }
      case 'confirmTeam': {
        const [action, login] = id.split(':');
        return action === 'voidExpense'
          ? save('expenses', { id: +login }, 'Расход аннулирован')
          : save('accounts', { action, login }, 'Доступ обновлён');
      }
    }
  }
  function form(path, x) {
    if (path === 'rates')
      return save(path, { ...x, fixedRub: +x.fixedRub, percentValue: +x.percentValue }, 'Ставка сохранена');
    if (path === 'expenses') return save(path, { ...x, amount: +x.amount }, 'Расход добавлен');
    if (path === 'accounts') return save(path, x, 'Доступ обновлён');
  }
  return { render, action, form };
};
