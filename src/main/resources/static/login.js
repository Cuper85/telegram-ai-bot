const form = document.forms[0];
if (location.search) form.querySelector('.error').textContent = 'Проверьте логин и пароль.';
fetch('/csrf', { cache: 'no-store' })
  .then((r) => r.json())
  .then(({ token }) => {
    form.elements._csrf.value = token;
    form.querySelector('button').disabled = false;
  })
  .catch(() => (form.querySelector('.error').textContent = 'Нет связи с сервером. Обновите страницу.'));
