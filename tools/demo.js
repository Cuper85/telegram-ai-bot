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
    return {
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
    const w = p.week[(new Date(v.date + 'T12:00').getDay() + 6) % 7];
    return p.active && w !== '-' && v.time >= w.slice(0, 5) && min(v.time) + v.minutes <= min(w.slice(6));
  }
  function book(x) {
    const old = state.visits.find((v) => v.id === x.id);
    if (x.action === 'reject' || x.action === 'cancel') {
      old.status = 'CANCELLED';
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
      Object.assign(
        state.clients.find((c) => c.id === v.clientId),
        { name: v.name, phone: v.phone },
      );
    }
  }
  function save(path, x) {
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
  return { get: () => structuredClone(state), save, reset: () => (state = seed()) };
})();
