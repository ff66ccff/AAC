'use strict';
const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const icon = name => '<svg class="icon" aria-hidden="true"><use href="#i-' + name + '"/></svg>';
const css = name => getComputedStyle(document.documentElement).getPropertyValue('--' + name).trim();
const pressed = (button, on) => button.setAttribute('aria-pressed', String(on));
const check = (button, on) => button.setAttribute('aria-checked', String(on));

let toastTimer;
function notify(message, symbol = 'check') {
  const toast = $('#toast');
  clearTimeout(toastTimer);
  toast.innerHTML = icon(symbol);
  toast.append(message);
  toast.classList.add('show');
  toastTimer = setTimeout(() => toast.classList.remove('show'), 2600);
}

// In-page navigation
const nav = $('#nav');
const menu = $('.menu');
function expand(open) {
  nav.classList.toggle('open', open);
  menu.setAttribute('aria-expanded', String(open));
  menu.innerHTML = icon(open ? 'close' : 'menu');
}
menu.onclick = () => expand(!nav.classList.contains('open'));
document.addEventListener('click', event => {
  if (!menu.contains(event.target) && nav.classList.contains('open')) expand(false);
});
document.addEventListener('keydown', event => {
  if (event.key === 'Escape' && nav.classList.contains('open')) {
    expand(false);
    menu.focus();
  }
});
const links = $$('a', nav);
function currentSection() {
  const last = window.innerHeight + scrollY >= document.documentElement.scrollHeight - 3;
  const active = last ? links.at(-1) : links.filter(a => $(a.hash).getBoundingClientRect().top <= 114).pop();
  links.forEach(a => a === active ? a.setAttribute('aria-current', 'location') : a.removeAttribute('aria-current'));
}
window.addEventListener('scroll', currentSection, {passive: true});
window.addEventListener('resize', currentSection);
currentSection();

function segments(parent, change = () => {}) {
  const buttons = $$(parent + ' .segments button');
  const select = index => {
    buttons.forEach((button, i) => pressed(button, i === index));
    change(index);
  };
  buttons.forEach((button, i) => button.onclick = () => select(i));
  select(0);
  return select;
}
const selectMode = segments('.controls');
$$('.controls [role=switch]').forEach(button => {
  button.onclick = () => check(button, button.getAttribute('aria-checked') !== 'true');
});
function updateRange(input) {
  const percent = 100 * (input.value - input.min) / (input.max - input.min);
  input.style.setProperty('--fill', percent + '%');
  const value = Number(input.value).toFixed(Number(input.dataset.digits || 0)) + (input.dataset.unit || '');
  input.nextElementSibling.value = value;
  input.setAttribute('aria-valuetext', value);
}
$$('input[type=range]').forEach(input => {
  input.addEventListener('input', () => updateRange(input));
  updateRange(input);
});

const key = $('.key');
let binding = 'T';
function listen(active) {
  key.classList.toggle('listening', active);
  $('span', key).textContent = active ? 'Press key…' : binding;
  key.setAttribute('aria-label', active ? 'Press a key, Escape to cancel' : 'Change keybind, currently ' + binding);
}
key.onclick = () => listen(!key.classList.contains('listening'));
key.onblur = () => listen(false);
key.onkeydown = event => {
  if (!key.classList.contains('listening') || event.key === 'Tab' || event.ctrlKey || event.altKey || event.metaKey) return;
  event.preventDefault();
  if (event.key !== 'Escape') {
    binding = event.key === ' ' ? 'Space' : event.key.length === 1 ? event.key.toUpperCase() : event.key;
  }
  listen(false);
};

// Local examples only. The client and module data never leave the page.
const clients = [
  ['Aether', '45412', '#FFBD71', '#DD682C', '#B9471A'],
  ['Lunar', '24646', '#C7ADFF', '#7452D8', '#5131A5'],
  ['Vanilla', '58992', '#92E179', '#9E653E', '#6D4029'],
  ['Forge', '40196', '#AFC4FF', '#5574B4', '#364C91'],
  ['Fabric', '65428', '#8CEEDF', '#3BAA9E', '#237887']
];
let selected = 0;
function cube([name, , top, left, right], index) {
  const detail = [
    '<path d="M27 17l-5 8h3l-1 5 5-9h-3z" fill="#fff"/>' ,
    '<path d="M29 26a5 5 0 0 1-3-9q-1 6 3 9" fill="#fff"/>',
    '<path d="M2 10l15 9 15-9v5l-15 9-15-9z" fill="#65BD66"/>',
    '<path d="M2 19l15 9 15-9v4l-15 9-15-9z" fill="#F5B455"/>',
    '<path d="M17 25l15-9v3l-15 9z" fill="#8CEEDF"/>'
  ][index];
  return `<svg class="cube" aria-hidden="true" viewBox="0 0 34 38">
    <path d="M2 10 17 1 32 10 17 19Z" fill="${top}"/>
    <path d="M2 10 17 19V37L2 28Z" fill="${left}"/>
    <path d="M32 10 17 19V37L32 28Z" fill="${right}"/>
    <path d="M2 10 17 1 25 6 10 15Z" fill="#fff" opacity=".23"/>
    <path d="M17 9l5 3-5 3-5-3zM4 16l7 4v5l-7-4z" opacity=".14"/>${detail}</svg>`;
}
const list = $('.list');
list.innerHTML = clients.map((c,i) => `<button class="client">${cube(c,i)}
  <span><strong>${c[0]} 1.8.9</strong><small>PID ${c[1]} · Running</small></span><span class="tag"></span></button>`).join('');
function selectClient(index) {
  selected = index;
  $$('.client').forEach((button,i) => {
    pressed(button, i === index);
    $('.tag',button).innerHTML = i === index ? icon('check') + 'Selected' : 'Ready';
  });
}
$$('.client').forEach((button,i) => button.onclick = () => selectClient(i));
selectClient(0);
$('#refresh').onclick = () => {
  list.scrollTop = 0;
  selectClient(0);
  notify('List refreshed · 5 sample clients', 'refresh');
};
$('#connect').onclick = () => notify(clients[selected][0] + ' 1.8.9 · Connected in preview');
$$('[data-action]').forEach(button => button.onclick = () => notify(button.textContent.trim() + ' selected'));

const modules = [
  ['Render','eye','Player ESP','Show name',48,0],
  ['World','world','Waypoints','Show labels',72,1],
  ['HUD','hud','Coordinates','Show units',30,2]
];
const colors = ['#42DCC4','#67E8F9','#A78BFA','#34D399'];
const search = $('.search input');
const rail = $('.rail');
const distance = $('#distance');
const toggle = $('#mod-switch');
const color = $('#color');
let activeModule, settings;
rail.innerHTML = modules.map(([name,symbol]) => '<button>' + icon(symbol) + name + '</button>').join('');
function showModule(index) {
  $$('.rail button').forEach((button,i) => pressed(button, i === index));
  $('.settings').hidden = index < 0;
  $('.no-results').hidden = index >= 0;
  if (index < 0) return;
  activeModule = index;
  const [category, , name, option] = modules[index];
  const state = settings[index];
  $('#category').textContent = category;
  $('#mod-name').textContent = name;
  $('#mod-state').textContent = state.on ? 'On' : 'Off';
  $('#mod-state').className = 'pill ' + (state.on ? 'green' : 'gray');
  $('#option').textContent = option;
  check(toggle, state.on);
  distance.value = state.distance;
  updateRange(distance);
  $('span',color).textContent = colors[state.color];
  $('i',color).style.background = colors[state.color];
  color.setAttribute('aria-label','Cycle color, currently ' + colors[state.color]);
}
function filterModules() {
  const term = search.value.toLowerCase().trim();
  const matches = modules.map(m => [m[0],m[2],m[3]].join(' ').toLowerCase().includes(term));
  $$('.rail button').forEach((b,i) => b.disabled = !matches[i]);
  showModule(matches[activeModule] ? activeModule : matches.indexOf(true));
}
function resetModules() {
  settings = modules.map(m => ({distance:m[4],color:m[5],on:true}));
  search.value = '';
  activeModule = 0;
  filterModules();
}
resetModules();
$$('.rail button').forEach((b,i) => b.onclick = () => showModule(i));
search.oninput = filterModules;
$('.no-results button').onclick = () => { search.value = ''; filterModules(); search.focus(); };
toggle.onclick = () => { settings[activeModule].on = !settings[activeModule].on; showModule(activeModule); };
distance.oninput = () => settings[activeModule].distance = distance.value;
color.onclick = () => {
  const state = settings[activeModule];
  state.color = (state.color + 1) % colors.length;
  showModule(activeModule);
};

const feedback = [
  ['Loading preview','Preparing the interface…','refresh',''],
  ['No clients found','Refresh the list to check again.','layers','gray'],
  ['Connected','Your selected client is ready.','check','green'],
  ['Connection failed','Select a client and try again.','warn','red']
];
let feedbackIndex = 0;
const selectFeedback = segments('.feedback', index => {
  feedbackIndex = index;
  const [title,copy,symbol,ink] = feedback[index];
  $('#state').className = ink;
  $('#state').innerHTML = index === 0 ?
    `<div class="row">${title}<span>44%</span></div>
     <div class="progress" role="progressbar" aria-label="Loading preview" aria-valuenow="44"><b></b></div><p>${copy}</p>` :
    icon(symbol) + '<strong>' + title + '</strong><p>' + copy + '</p>';
});
$('#toast-demo').onclick = () => {
  const [title, , symbol] = feedback[feedbackIndex];
  notify(title,symbol);
};
$('#reset').onclick = () => {
  selectMode(0);
  $$('.controls [role=switch]').forEach((b,i) => check(b,i === 0));
  $$('.controls input').forEach(input => {input.value = input.defaultValue; updateRange(input);});
  binding = 'T';
  listen(false);
  selectClient(0);
  list.scrollTop = 0;
  resetModules();
  selectFeedback(0);
  notify('Component examples reset', 'reset');
};

// Read samples from the same custom properties as the gallery.
const families = [
  {'Surfaces': 'canvas shell panel tile control', 'Brand': 'emerald cyan violet brand',
   'Text & feedback': 'text body muted success warning danger'},
  {'Type scale':'display section title regular caption', 'System stacks': 'font mono'},
  {'Spacing':'space-1 space-2 space-3 space-4 space-5 space-6 space-8 space-12',
   'Corner radii':'radius-sm radius-md radius-lg radius-pill'},
  {'Borders & elevation':'line outline shadow glow'}
];
function sample(name, value, family) {
  const box = document.createElement('span');
  box.className = 'sample';
  if (!family || name === 'line') box.style.background = value;
  else if (family === 1) {
    box.textContent = 'Aa';
    box.style.fontSize = value.endsWith('px') ? value : '20px';
    box.style.fontFamily = 'var(--' + (name === 'mono' ? 'mono' : 'font') + ')';
  } else {
    const shape = document.createElement('i');
    if (name.startsWith('space')) shape.style.width = value;
    else if (name.startsWith('radius')) shape.style.borderRadius = value;
    else {
      shape.style.background = css('panel');
      shape.style.borderRadius = '8px';
      if (name === 'outline') shape.style.border = value;
      else shape.style.boxShadow = value;
    }
    box.append(shape);
  }
  return box;
}
async function copyToken(name) {
  const variable = 'var(--' + name + ')';
  try {
    await navigator.clipboard.writeText(variable);
  } catch {
    const previous = document.activeElement;
    const field = document.createElement('textarea');
    field.value = variable;
    field.style.cssText = 'position:fixed;top:0;opacity:0';
    document.body.append(field);
    field.select();
    let copied = false;
    try { copied = document.execCommand('copy'); } catch { /* Manual fallback below */ }
    field.remove();
    previous.focus({preventScroll:true});
    if (!copied) { window.prompt('Copy the CSS variable', variable); return; }
  }
  notify('Copied ' + variable);
}
segments('.tokens', family => {
  const library = $('#token-library');
  library.replaceChildren();
  for (const [title,names] of Object.entries(families[family])) {
    const heading = document.createElement('h4');
    heading.textContent = title;
    const group = document.createElement('div');
    group.className = 'token-group';
    names.split(' ').forEach(name => {
      const value = css(name);
      const button = document.createElement('button');
      button.className = 'token';
      button.title = 'Copy var(--' + name + ')';
      const code = document.createElement('code');
      code.textContent = '--' + name;
      const label = document.createElement('small');
      label.textContent = name === 'brand' ? '105° · 0 / 52 / 100%' : value;
      button.append(sample(name,value,family),code,label);
      button.onclick = () => copyToken(name);
      group.append(button);
    });
    library.append(heading,group);
  }
});

// All image paths resolve relative to index.html, including the double PNG suffix.
function screen(selector, prefix, suffix, variants) {
  const root = $(selector);
  const control = $('select',root);
  variants.forEach(([label],i) => control.add(new Option(label,i)));
  function choose() {
    const [label,slug,caption] = variants[control.value];
    const image = $('img',root);
    image.src = '../shots/' + prefix + slug + suffix;
    image.alt = 'AAC ' + control.getAttribute('aria-label') + ' — ' + label;
    $('a',root).href = image.src;
    $('figcaption',root).innerHTML = caption;
  }
  control.onchange = choose;
  choose();
}
screen('#loader','injector/aac_astra_impl_','.png',[
  ['Client list','list','<strong>520 × 578 logical px.</strong> The landscape frames the identity. Selection carries from the outlined row into the summary above the primary action.'],
  ['Hover','hover','<strong>Hover.</strong> A cooler surface lifts the second row while the selected row keeps its check and gradient border.'],
  ['Selection','hover2','<strong>Selection.</strong> A leading stripe and check identify the third row even when the pointer leaves.'],
  ['Scroll','scroll','<strong>Scroll.</strong> The list moves under a fixed heading. The summary keeps the current choice visible offscreen.'],
  ['Empty','empty','<strong>Empty.</strong> A centered illustration and instructions replace rows. The primary action stays in place, disabled.'],
  ['Early progress','busy_early','<strong>Progress at 26%.</strong> Identity moves to the center and the client name stays next to the percentage.'],
  ['Loading','busy','<strong>Progress at 44%.</strong> The list gives way to a single task with a determinate bar and stage markers.'],
  ['Success','success','<strong>Success.</strong> A large check, explicit result, and one completion button make the next step clear.'],
  ['Error','error','<strong>Error.</strong> An alert replaces the mark. A brief explanation sits above a full-width return action.'],
  ['Inline error','error_strip','<strong>Recovery.</strong> The error strip sits immediately above retry, preserving the selected client and list position.']
]);
screen('#overlay-screen','clickgui/','.png.png',[
  ['Settings','triggerbot','<strong>Three columns.</strong> Read from category to module to settings. Search spans the top, while the key hints and enabled count share the footer.'],
  ['Render','esp','<strong>Wide settings.</strong> The right column grows to fit a larger range track. The title, status, and keybind stay together.'],
  ['Search','search','<strong>Search.</strong> The highlighted field and match count lead into the filtered middle column.'],
  ['No results','empty','<strong>No results.</strong> Separate empty messages explain the missing match and the next step in the settings pane.'],
  ['Keybind','listen','<strong>Listening.</strong> The violet shortcut becomes a cyan prompt. Its position beside Settings stays fixed.'],
  ['Chinese','listen-zh','<strong>Localization.</strong> Category counts and control columns retain alignment across different label lengths.'],
  ['Scrolled','scroll','<strong>Scrolling.</strong> The module list reaches the final row without shifting the category rail or footer.'],
  ['427 × 240','small','<strong>Compact canvas.</strong> Counts indicate hidden rows. Core controls retain their order as secondary labels shorten.'],
  ['300 × 170','small300','<strong>Minimum preview.</strong> This size shows hierarchy only. Use a larger canvas for legibility and keyboard navigation.']
]);
