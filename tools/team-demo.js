// Local fixtures. Never served by the Spring application. No passwords are stored here.
window.lunaDemo = ((base) => {
  const initial = base.get();
  const names = initial.staff.map((p) => p.name);
  const day = (n) => new Date(Date.parse(initial.today) + 86400000 * n).toISOString().slice(0, 10);
  const now = initial.today + 'T13:18:00+03:00';
  const owner = { login: 'admin', role: 'OWNER', staff: null };
  const manager = { login: 'reception', role: 'MANAGER', staff: null };
  let me, rates, expenses, accounts, events;
  function seed() {
    me = owner;
    accounts = [
      manager,
      ...names.map((staff, i) => ({ staff, login: ['anna', 'maria', 'eva', 'sofia'][i], role: 'MASTER' })),
    ].map((a) => ({ ...a, enabled: true }));
    rates = names.map((staff, i) => ({
      id: i + 1,
      staff,
      percentValue: [40, 38, 42, 35][i],
      fixedRub: [0, 100, 0, 150][i],
      effective: day(-240),
    }));
    expenses = [
      ['SUPPLIES', 4900, 0, 'Материалы для маникюра'],
      ['MARKETING', 2400, -1, 'Продвижение студии'],
      ['RENT', 11200, -2, 'Аренда за неделю'],
      ['UTILITIES', 1800, -3, 'Связь и интернет'],
      ['TAX', 3250, -4, 'Налог'],
      ['RENT', 11200, -9, 'Аренда за неделю'],
    ].map(([category, amount, n, memo], i) => ({
      category,
      amount,
      incurred: day(n),
      memo,
      id: i + 1,
      voided: false,
    }));
    events = [
      ['reception', 'MANAGER', 'Новая запись', '№ 107'],
      ['anna', 'MASTER', 'Визит состоялся', '№ 101'],
      ['admin', 'OWNER', 'Добавление расхода', '№ 1 · 4 900 ₽'],
    ].map(([actor, positionName, operation, subject], i) => ({
      actor,
      positionName,
      operation,
      subject,
      occurred: new Date(Date.parse(now) - (i + 1) * 29 * 60000).toISOString(),
    }));
  }
  seed();
  function log(operation, subject) {
    events.unshift({ actor: me.login, positionName: me.role, operation, subject, occurred: now });
  }
  function get() {
    const db = base.get();
    db.me = me;
    if (me.role === 'MANAGER') {
      delete db.deliveries;
      db.settings = { title: db.settings.title };
      return db;
    }
    const master = me.role === 'MASTER';
    const canSee = (r) => !master || r.staff === me.staff;
    const totals = new Map();
    for (const p of db.payments) totals.set(p.account, (totals.get(p.account) || 0) + p.amount);
    const lines = db.visits
      .filter((v) => canSee(v) && v.status === 'CONFIRMED')
      .map((v) => {
        const rate = rates
          .filter((r) => r.staff === v.staff && r.effective <= v.date)
          .sort((a, b) => b.effective.localeCompare(a.effective))[0];
        const net = v.attended ? totals.get(v.account || v.id) || 0 : 0;
        const payout = v.attended && rate ? rate.fixedRub + Math.round((net * rate.percentValue) / 100) : null;
        const { id, staff, date, time, minutes, service, attended, rating } = v;
        return {
          id,
          staff,
          date,
          time,
          minutes,
          service,
          attended,
          rating,
          net,
          payout,
          firstName: v.name.split(' ')[0],
          fixedRub: rate?.fixedRub,
          percentValue: rate?.percentValue,
        };
      });
    const business = { lines, rates: rates.filter(canSee) };
    if (master)
      return {
        me,
        zone: db.zone,
        today: db.today,
        now: db.now,
        settings: { title: db.settings.title },
        staff: db.staff.filter((p) => p.name === me.staff),
        rules: db.rules.filter(canSee),
        business,
      };
    return { ...db, business: { ...business, accounts, expenses, events } };
  }
  const operations = {
    staff: 'Настройки мастера',
    visits: 'Запись',
    clients: 'Карточка клиента',
    rules: 'Изменение графика',
    waitlist: 'Лист ожидания',
    payments: 'Расчёты',
    services: 'Услуги и цены',
    reminders: 'Напоминания',
    reviews: 'Отзыв',
    settings: 'Настройки студии',
    crm: 'Правила CRM',
  };
  function save(path, x) {
    const require = (valid, msg) => {
      if (!valid) throw new Error(msg);
    };
    if (me.role === 'MASTER') {
      require(path === 'attendance' && get().business.lines.some((v) => v.id === x.id), 'Действие недоступно');
    }
    if (me.role === 'MANAGER')
      require(['visits', 'attendance', 'payments', 'clients', 'reviews', 'waitlist'].includes(
        path,
      ), 'Действие недоступно');
    if (path === 'rates') {
      const existing = rates.find((r) => r.staff === x.staff && r.effective === x.effective);
      if (existing) Object.assign(existing, x);
      else rates.push({ ...x, id: rates.length + 1 });
      log('Ставка мастера', x.staff + ' · ' + x.effective + ' · ' + x.fixedRub + ' ₽ + ' + x.percentValue + '%');
    } else if (path === 'expenses') {
      if (x.id) expenses.find((e) => e.id === x.id).voided = true;
      else expenses.unshift({ ...x, id: expenses.length + 1, voided: false });
      log(x.id ? 'Аннулирование расхода' : 'Добавление расхода', '№ ' + (x.id || expenses.length));
    } else if (path === 'accounts') {
      const login = x.login.trim().toLowerCase();
      const account = accounts.find((e) => e.login === login);
      if (x.action === 'create') {
        require(!account && login !== 'admin', 'Логин уже используется');
        require(x.role === 'MANAGER' || !accounts.some((a) => a.staff === x.staff), 'У мастера уже есть кабинет');
        accounts.push({ role: x.role, login, enabled: true, staff: x.role === 'MASTER' ? x.staff : null });
      } else if (x.action !== 'reset') {
        require(x.action === 'disable' ||
          !account.staff ||
          base.get().staff.some((p) => p.name === account.staff && p.active), 'Сначала активируйте мастера.');
        account.enabled = x.action === 'enable';
      }
      log(
        {
          reset: 'Смена пароля',
          create: 'Создание доступа',
          disable: 'Отключение доступа',
          enable: 'Включение доступа',
        }[x.action],
        login,
      );
    } else {
      const result = base.save(path, x);
      if (path === 'staff' && !x.active)
        accounts.filter((a) => a.staff === x.name).forEach((a) => (a.enabled = false));
      if (path !== 'simulate')
        log(
          path === 'attendance' ? (x.attended ? 'Визит состоялся' : 'Неявка') : operations[path] || 'Изменение',
          x.id ? '№ ' + x.id : 'Демо',
        );
      return result;
    }
  }
  return {
    get,
    save,
    reset: () => {
      base.reset();
      seed();
    },
    roles: () => [owner, ...accounts.filter((a) => a.enabled)],
    switchUser: (login) => {
      me = [owner, ...accounts].find((a) => a.login === login && (a.enabled || a === owner)) || owner;
    },
  };
})(window.lunaDemo);
