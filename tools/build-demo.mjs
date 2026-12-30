// node tools/build-demo.mjs path/to/Luna-AI-Admin.html
import { readFileSync, writeFileSync } from 'node:fs';
const file = (name) => readFileSync(new URL('../src/main/resources/static/' + name, import.meta.url));
const font = 'data:font/woff2;base64,' + file('ui.woff2').toString('base64');
const logo = 'data:image/svg+xml;base64,' + file('mark.svg').toString('base64');
const css = file('ui.css').toString().replace('ui.woff2', font);
const data = ['demo.js', 'team-demo.js']
  .map((name) => readFileSync(new URL(name, import.meta.url), 'utf8'))
  .join('\n');
const start = process.argv.includes('--team')
  ? 'window.lunaDemo.startTeam = true;\n'
  : process.argv.includes('--clients')
    ? 'window.lunaDemo.startClients = true;\n'
    : '';
const app = file('app.js').toString();
const page = file('index.html')
  .toString()
  .replace('<link rel="stylesheet" href="ui.css">', () => '<style>' + css + '</style>')
  .replace('<script src="work.js"></script>', () => '<script>' + file('work.js') + '</script>')
  .replace('<script src="crm.js"></script>', () => '<script>' + file('crm.js') + '</script>')
  .replace('<script src="team.js"></script>', () => '<script>' + file('team.js') + '</script>')
  .replace('<script src="app.js"></script>', () => '<script>' + data + '\n' + start + app + '</script>')
  .replaceAll('mark.svg', logo)
  .replace(
    '</head>',
    () =>
      '<meta http-equiv="Content-Security-Policy" content="connect-src \'none\'; form-action \'none\'; img-src data:; font-src data:">\n<!--\n' +
      file('manrope.txt') +
      '\n-->\n</head>',
  );
writeFileSync(process.argv[2] || 'Luna-AI-Admin.html', page);
