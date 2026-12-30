// In-memory adapter for the standalone sample only. Never served by the application.
window.lunaDemo = (() => {
  const pad = (n) => String(n).padStart(2, '0');
  const time = (n) => pad(Math.floor(n / 60)) + ':' + pad(n % 60);
  const min = (t) => +t.slice(0, 2) * 60 + +t.slice(3, 5);
  const date = (offset) => {
    const d = new Date();
    d.setDate(d.getDate() + offset);
    return [d.getFullYear(), pad(d.getMonth() + 1), pad(d.getDate())].join('-');
  };
  const ok = 'CONFIRMED',
    wait = 'WAITING_CONFIRMATION';
  function seed() {
    const names = ['Анна Белова', 'Мария Волкова', 'Ева Орлова', 'София Левина'];
    const clients = [
      'Алина Соколова',
      'Полина Ким',
      'Дарья Орехова',
      'Елена Смирнова',
      'Вера Котова',
      'Ксения Макеева',
      'Виктория Миронова',
      'Ольга Лебедева',
      'Екатерина Ли',
      'Анна Фомина',
      'Елизавета Павлова',
      'Юлия Морозова',
      'Марина Петрова',
      'Валерия Кузнецова',
      'Алиса Мельник',
      'Кира Лапина',
      'Инна Маркова',
      'Нина Жданова',
      'Лидия Долина',
      'Яна Портнова',
      'Арина Светлова',
      'Ирина Климова',
      'Светлана Баринова',
      'Дарья Фролова',
    ].map((name, i) => ({ id: i + 1, name, phone: '+7 (000) 000-00-' + pad(i + 1) }));
    const services = [
      ['Маникюр с гель-лаком', 120, 3200],
      ['Маникюр без покрытия', 60, 1600],
      ['Педикюр с покрытием', 90, 3600],
      ['Укрепление ногтей', 60, 1800],
      ['Дизайн ногтей', 60, 1200],
      ['Японский маникюр', 90, 2400],
      ['Наращивание ногтей', 150, 4500],
    ].map(([name, minutes, price], i) => ({
      id: i + 1,
      name,
      minutes,
      price,
      active: true,
      startingAt: false,
      staff: names.slice(),
    }));
    const staff = names.map((name, i) => ({
      name,
      active: true,
      week: Array(7).fill(['10:00-20:00', '10:00-21:00', '11:00-20:00', '10:00-19:00'][i]),
    }));
    const visits = [];
    function visit(offset, i, start, j, client, pending) {
      const s = services[j],
        c = clients[client % clients.length];
      visits.push({
        id: 100 + visits.length,
        date: date(offset),
        time: start,
        staff: names[i],
        clientId: c.id,
        name: c.name,
        phone: c.phone,
        status: pending ? wait : ok,
        service: s.name,
        minutes: s.minutes,
        price: s.price,
      });
    }
    [
      [
        [0, 0],
        [150, 1],
        [270, 2],
        [390, 5, 1],
        [510, 3],
      ],
      [
        [30, 2],
        [150, 0],
        [300, 4],
        [390, 0],
        [540, 1, 1],
      ],
      [
        [60, 1],
        [150, 5],
        [270, 6],
        [450, 1],
      ],
      [
        [0, 5],
        [120, 1],
        [210, 2, 1],
        [330, 0],
        [480, 3],
      ],
    ].forEach((rows, i) => rows.forEach(([t, j, p], k) => visit(0, i, time(600 + t), j, k * 4 + i, p)));
    for (let d = -25; d <= 26; d++) {
      if (!d) continue;
      const count = d < 0 ? [8, 16, 11, 18, 12, 15][(d + 30) % 6] : 6 + ((d * 7) % 11);
      for (let k = 0; k < count; k++) {
        const index = (k + Math.abs(d)) % 4,
          step = Math.floor(k / 4);
        const kind = (step + d + 30 + index * 3) % 6;
        visit(
          d,
          index,
          time((index === 2 ? 660 : 600) + step * 120),
          step === 4 ? 1 : kind,
          Math.abs(d) + k,
          false,
        );
      }
    }
    const rules = [
      { id: 1, staff: names[0], first: date(0), last: date(0), kind: 'LUNCH', start: '13:30', end: '14:30' },
    ];
    clients.forEach((c, i) => {
      c.telegram = i !== 21;
      c.notes = '';
      c.preferences = '';
    });
    clients[0].preferences = 'Предпочитает первую половину дня';
    const waitlist = [19, 20, 21].map((i, j) => ({
      id: j + 1,
      clientId: i + 1,
      name: clients[i].name,
      phone: clients[i].phone,
      telegram: clients[i].telegram,
      service: services[j === 0 ? 2 : 1].name,
      staff: names[j],
      state: 'WAITING',
      first: date(0),
      last: date(7),
      start: '14:00',
      end: '19:00',
    }));
    const payments = [];
    for (const v of visits
      .filter((v) => v.status === ok && v.date + time(min(v.time) + v.minutes) <= date(0) + '13:18')
      .sort((a, b) => (a.date + a.time).localeCompare(b.date + b.time))) {
      v.discount = v.id % 5 === 0 ? 200 : 0;
      payments.push({
        id: payments.length + 1,
        account: v.id,
        visitId: v.id,
        date: v.date,
        time: time(min(v.time) + v.minutes),
        method: ['CARD', 'CASH', 'TRANSFER'][v.id % 3],
        amount: v.price - v.discount,
      });
    }
    return {
      rules,
      waitlist,
      payments,
      reminderMinutes: 1440,
      today: date(0),
      now: '13:18',
      zone: 'Europe/Moscow',
      settings: {
        title: 'Luna Nail Studio',
        assistant: true,
        tone: 'Дружелюбно',
        greeting:
          'Здравствуйте! Я Луна, помощник Luna Nail Studio. Подскажу цены и помогу выбрать удобное время для визита.',
        information: 'Москва. Студия открыта каждый день с 10:00 до 21:00.',
      },
      staff,
      clients,
      visits,
      services,
      keyConfigured: true,
      revision: 0,
    };
  }
  let state = seed();
  function require(condition, text) {
    if (!condition) throw Error(text);
  }
  const upcoming = (v) => v.date + v.time > state.today + state.now;
  function fits(p, v) {
    return workDay(p, v.date, state.rules).fits(min(v.time), v.minutes);
  }

  const canFit = (date, staff, t, duration, user) =>
    date + time(t) > state.today + state.now &&
    workDay(
      state.staff.find((p) => p.name === staff),
      date,
      state.rules,
    ).fits(t, duration) &&
    !state.visits.some(
      (v) =>
        v.status === ok &&
        (v.staff === staff || v.clientId === user) &&
        v.date === date &&
        t < min(v.time) + v.minutes &&
        min(v.time) < t + duration,
    );
  function offeredTimeAvailable(w) {
    const service = state.services.find(
      (s) => s.name === w.service && s.active && s.staff.includes(w.offeredStaff),
    );
    return (
      service &&
      service.price === w.price &&
      service.startingAt === w.startingAt &&
      service.minutes === w.minutes &&
      canFit(w.offered.slice(0, 10), w.offeredStaff, min(w.offered.slice(11, 16)), w.minutes, w.clientId)
    );
  }
  function refreshOffers() {
    for (const w of state.waitlist) {
      if (w.state === 'OFFERED' && !offeredTimeAvailable(w))
        Object.assign(w, { state: 'WAITING', offered: null, offeredStaff: null, sourceId: null });
    }
  }
  function release(old) {
    refreshOffers();
    const offered = new Set();
    for (const w of state.waitlist) {
      if (offered.has(w.clientId)) continue;
      if (
        w.state !== 'WAITING' ||
        w.clientId === old.clientId ||
        (w.staff && w.staff !== old.staff) ||
        old.date < w.first ||
        old.date > w.last
      )
        continue;
      const s = state.services.find((s) => s.name === w.service && s.active && s.staff.includes(old.staff));
      if (!s) continue;
      const first = Math.max(min(old.time), min(w.start)),
        limit = Math.min(min(w.end), min(old.time) + old.minutes);
      for (let t = first; t + s.minutes <= limit; t++) {
        if (!canFit(old.date, old.staff, t, s.minutes, w.clientId)) continue;
        Object.assign(w, {
          state: 'OFFERED',
          offered: old.date + 'T' + time(t),
          sourceId: old.id,
          offeredStaff: old.staff,
          price: s.price,
          minutes: s.minutes,
          startingAt: s.startingAt,
        });
        offered.add(w.clientId);
        break;
      }
    }
  }
  function business(path, x) {
    if (path === 'clients') {
      require(x.name.trim() &&
        ((!x.phone && state.clients.find((c) => c.id === x.id)?.telegram) ||
          (/^\+?[\d ()-]+$/.test(x.phone) &&
            /^\d{7,15}$/.test(x.phone.replace(/\D/g, '')))), 'Проверьте имя и телефон.');
      if (x.id)
        Object.assign(
          state.clients.find((c) => c.id === x.id),
          x,
        );
      else state.clients.unshift({ ...x, id: state.clients.length + 1, telegram: false });
    }
    if (path === 'rules') {
      const old = state.rules;
      const staff = x.id ? old.find((r) => r.id === x.id).staff : x.staff;
      if (!x.id) {
        require(x.first <= x.last &&
          (!x.start ||
            (x.start >= '10:00' && x.end <= '21:00' && x.start < x.end)), 'Проверьте даты и время смены.');
        const group = (k) => (['OFF', 'VACATION', 'SICK'].includes(k) ? 'off' : k);
        require(['BUFFER', 'LUNCH'].includes(x.kind) ||
          !old.some(
            (r) => r.staff === staff && r.first <= x.last && r.last >= x.first && group(r.kind) === group(x.kind),
          ), 'Период пересекается с другим изменением.');
      }
      state.rules = x.id
        ? old.filter((r) => r.id !== x.id)
        : [...old, { ...x, id: Math.max(0, ...old.map((r) => r.id)) + 1 }];
      const conflict = state.visits.find(
        (v) =>
          v.staff === staff &&
          v.status === ok &&
          v.date + time(min(v.time) + v.minutes) > state.today + state.now &&
          !fits(
            state.staff.find((p) => p.name === staff),
            v,
          ),
      );
      if (conflict) {
        state.rules = old;
        throw Error('Сначала перенесите запись №' + conflict.id + ' в ' + conflict.time + '.');
      }
    }
    if (path === 'reminders') state.reminderMinutes = x.minutes;
    if (path === 'payments') {
      const v = state.visits.find((v) => v.id === x.id);
      const account = v.account || v.id;
      const net = state.payments.filter((p) => p.account === account).reduce((s, p) => s + p.amount, 0) + x.amount;
      require(x.price >= v.price &&
        x.discount <= x.price &&
        net >= 0 &&
        net <= x.price - x.discount, 'Проверьте сумму, скидку и остаток.');
      v.finalPrice = x.price;
      v.discount = x.discount;
      if (x.amount)
        state.payments.push({
          id: state.payments.length + 1,
          visitId: v.id,
          account,
          date: state.today,
          time: state.now,
          amount: x.amount,
          method: x.method,
        });
    }
    if (path === 'waitlist') {
      if (x.id) {
        const w = state.waitlist.find((w) => w.id === x.id);
        if (x.action === 'take') {
          const date = w.offered.slice(0, 10),
            time = w.offered.slice(11, 16);
          require(offeredTimeAvailable(w), 'Время или условия изменились.');
          book({
            action: 'create',
            staff: w.offeredStaff,
            date,
            time,
            clientId: w.clientId,
            name: w.name,
            phone: w.phone,
            service: w.service,
          });
          w.state = 'BOOKED';
          return 'Запись подтверждена';
        }
        w.state = x.action === 'stop' ? 'CLOSED' : 'WAITING';
        w.offered = null;
        w.offeredStaff = null;
      } else {
        const c = state.clients.find((c) => c.id === x.clientId);
        require(x.consent, 'Требуется согласие клиента.');
        require(x.first <= x.last &&
          x.start >= '10:00' &&
          x.end <= '21:00' &&
          min(x.end) - min(x.start) >=
            state.services.find((s) => s.name === x.service)
              .minutes, 'Проверьте период ожидания и длительность услуги.');
        state.waitlist.push({
          ...x,
          id: state.waitlist.length + 1,
          state: 'WAITING',
          name: c.name,
          phone: c.phone,
          telegram: c.telegram,
        });
      }
    }
    state.revision++;
  }

  function book(x) {
    const old = state.visits.find((v) => v.id === x.id);
    if (x.action === 'reject' || x.action === 'cancel') {
      old.status = 'CANCELLED';
      if (x.action === 'cancel') release(old);
      return;
    }
    const s = state.services.find((s) => s.name === (old?.service || x.service));
    const v =
      x.action === 'confirm'
        ? old
        : {
            id: state.visits.length + 100,
            name: old?.name || x.name,
            phone: old?.phone || x.phone,
            clientId: old?.clientId || x.clientId,
            staff: x.staff,
            service: s.name,
            date: x.date,
            time: x.time,
            minutes: old?.minutes || s.minutes,
            price: old?.price ?? s.price,
            originalId: old?.id,
            account: old?.account || old?.id,
            discount: old?.discount,
            finalPrice: old?.finalPrice,
          };
    require(/^\+?[\d ()-]+$/.test(v.phone) &&
      /^\d{10,15}$/.test(v.phone.replace(/\D/g, '')), 'Проверьте телефон.');
    require(upcoming(v), 'Выберите время в будущем.');
    require(x.action !== 'move' ||
      v.date + v.time + v.staff !== old.date + old.time + old.staff, 'Укажите другое время или мастера.');
    require(s.active &&
      s.staff.includes(v.staff) &&
      fits(
        state.staff.find((p) => p.name === v.staff),
        v,
      ), 'Проверьте график и услугу мастера.');
    require(!state.visits.some(
      (r) =>
        r !== old &&
        r.status === ok &&
        v.staff === r.staff &&
        v.date === r.date &&
        min(v.time) < min(r.time) + r.minutes &&
        min(r.time) < min(v.time) + v.minutes,
    ), 'Мастер уже занят в это время.');
    v.status = ok;
    if (v !== old) {
      if (old) {
        old.status = 'CANCELLED';
        old.replacedBy = v.id;
      }
      state.visits.unshift(v);
      if (old) release(old);
      Object.assign(
        state.clients.find((c) => c.id === v.clientId),
        { name: v.name, phone: v.phone },
      );
    }
  }
  function save(path, x) {
    if (['payments', 'rules', 'clients', 'reminders', 'waitlist'].includes(path)) return business(path, x);
    if (path === 'visits') return book(x);
    if (path === 'settings') state.settings = x;
    else {
      const list = state[path];
      const isNew = path === 'staff' ? x.create : !x.id;
      const match = list.find((r) => r.name.toLowerCase() === x.name.toLowerCase());
      require(!match || !isNew, 'Такое имя уже используется.');
      require(x.name.trim(), 'Укажите название.');
      if (path === 'services') {
        require(!x.active || x.staff.length, 'Укажите мастеров.');
        if (isNew) x.id = list.length + 1;
      } else {
        require(!x.active || x.week.some((w) => w !== '-'), 'Добавьте хотя бы одну смену.');
        require(x.week.every((w) => w === '-' || w.slice(0, 5) < w.slice(6)), 'Проверьте время смены.');
        const conflict = state.visits.find(
          (v) =>
            v.staff === x.name &&
            v.status === ok &&
            v.date + time(min(v.time) + v.minutes) > state.today + state.now &&
            !fits(x, v),
        );
        require(!conflict, 'Сначала перенесите запись №' + conflict?.id + ' за пределами смены.');
      }
      if (isNew) list.push(x);
      else Object.assign(match, x);
    }
    state.revision++;
  }
  return {
    get: () => {
      refreshOffers();
      return structuredClone(state);
    },
    save,
    reset: () => (state = seed()),
  };
})();
