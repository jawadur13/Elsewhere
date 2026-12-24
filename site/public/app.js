// The sky maths is the same as in the app (core/Sun.kt and core/Labels.kt).
(() => {
  const PLACES = {
    'tokyo': ['Tokyo', 35.6762, 139.6503, 'Asia/Tokyo'],
    'paris': ['Paris', 48.8566, 2.3522, 'Europe/Paris'],
    'new-york': ['New York', 40.7128, -74.006, 'America/New_York'],
    'london': ['London', 51.5074, -0.1278, 'Europe/London'],
    'istanbul': ['Istanbul', 41.0082, 28.9784, 'Europe/Istanbul'],
    'dubai': ['Dubai', 25.2048, 55.2708, 'Asia/Dubai'],
    'singapore': ['Singapore', 1.3521, 103.8198, 'Asia/Singapore'],
    'sydney': ['Sydney', -33.8688, 151.2093, 'Australia/Sydney'],
    'cairo': ['Cairo', 30.0444, 31.2357, 'Africa/Cairo'],
    'sao-paulo': ['São Paulo', -23.5505, -46.6333, 'America/Sao_Paulo'],
  };
  const root = document.documentElement;
  const rad = Math.PI / 180;

  /** The sun's height above the horizon in degrees. */
  function sunHeight(lat, lon, at) {
    const days = at / 86400000 - 10957.5;
    const anomaly = (357.529 + 0.98560028 * days) * rad;
    const longitude = (280.459 + 0.98564736 * days + 1.915 * Math.sin(anomaly) + 0.02 * Math.sin(2 * anomaly)) * rad;
    const tilt = (23.439 - 0.00000036 * days) * rad;
    const ascension = Math.atan2(Math.cos(tilt) * Math.sin(longitude), Math.cos(longitude));
    const declination = Math.asin(Math.sin(tilt) * Math.sin(longitude));
    const hour = (280.46061837 + 360.98564736629 * days + lon) * rad - ascension;
    return Math.asin(Math.sin(lat * rad) * Math.sin(declination) + Math.cos(lat * rad) * Math.cos(declination) * Math.cos(hour)) / rad;
  }
  const isUp = (lat, lon, at) => sunHeight(lat, lon, at) > -0.833;

  /** The next or previous sunrise or sunset within 24 hours. */
  function crossing(lat, lon, from, step) {
    const up = isUp(lat, lon, from);
    let near = from;
    for (let i = 0; i < 144; i++) {
      let far = near + step;
      if (isUp(lat, lon, far) !== up) {
        for (let j = 0; j < 10; j++) {
          const middle = (near + far) / 2;
          if (isUp(lat, lon, middle) === up) near = middle; else far = middle;
        }
        return far;
      }
      near = far;
    }
    return null;
  }

  const clock = (at, zone) =>
    new Intl.DateTimeFormat('en-US', { hour: 'numeric', minute: '2-digit', timeZone: zone }).format(at).toLowerCase().replace(/\s/g, '\u00a0');

  function skyline([, lat, lon, zone], at) {
    const next = crossing(lat, lon, at, 600000);
    const previous = crossing(lat, lon, at, -600000);
    let light;
    if (isUp(lat, lon, at)) light = next === null ? 'the sun’s up all day' : `sunset at ${clock(next, zone)}`;
    else if (next === null) light = 'no sun today';
    else if (previous !== null && at - previous < next - at) light = `sun went down at ${clock(previous, zone)}`;
    else light = `sunrise at ${clock(next, zone)}`;
    return `${clock(at, zone)} there, ${light}`;
  }

  const asked = new URLSearchParams(location.search).get('place');
  let current = Object.hasOwn(PLACES, asked) ? asked : 'tokyo';

  /** Paints the page with the sky at the current place. Runs before the first paint. */
  function paint() {
    const [, lat, lon] = PLACES[current];
    const height = sunHeight(lat, lon, Date.now());
    const phase = height >= 4 ? 'day' : height >= -8 ? 'dusk' : 'night';
    root.dataset.phase = phase;
    // As in the app: the sun sits at its real height, half behind the band at dusk. The moon has one height.
    root.style.setProperty('--lift', phase === 'day' ? (0.25 + 0.75 * Math.min(height / 60, 1)).toFixed(3) : phase === 'dusk' ? '0' : '0.62');
  }
  root.classList.add('js');
  paint();

  document.addEventListener('DOMContentLoaded', () => {
    const $ = (selector, from = document) => from.querySelector(selector);
    const all = (selector, from = document) => [...from.querySelectorAll(selector)];
    const still = matchMedia('(prefers-reduced-motion: reduce)');
    const cities = all('.discs li');

    function show() {
      const now = Date.now();
      $('#place').textContent = PLACES[current][0];
      $('#skyline').textContent = skyline(PLACES[current], now);
      all('[data-place]').forEach((b) => b.setAttribute('aria-pressed', b.dataset.place === current));
      $('meta[name=theme-color]').content = { day: '#8ccbea', dusk: '#123b61', night: '#081a30' }[root.dataset.phase];
      cities.forEach((city, i) => {
        const [, lat, lon, zone] = PLACES[$('button', city).dataset.place];
        const height = sunHeight(lat, lon, now);
        const up = isUp(lat, lon, now);
        // The square root spreads out cities whose sun is close to the horizon.
        const depth = Math.sqrt(Math.min(Math.abs(height), 90) / 90);
        city.style.setProperty('--x', i);
        city.style.setProperty('--y', (up ? 1 - depth : depth).toFixed(3));
        $('.clock', city).textContent = clock(now, zone);
        const home = $(up ? '#light' : '#dark');
        if (city.parentElement !== home) home.append(city);
      });
    }
    show();
    setInterval(() => { paint(); show(); }, 30000);

    document.addEventListener('click', (event) => {
      const button = event.target.closest('[data-place]');
      if (!button || button.dataset.place === current) return;
      current = button.dataset.place;
      paint();
      show();
      button.focus({ preventScroll: true });
    });

    // The route. Lengths and times are worked out the way the app does it.
    const km = 4.667;
    const laps = { 5: 26, 10: 15, 18: 9, 40: 5 };
    let kmh = 5, travelled = 0.55, direction = 1, last = 0, visible = false;
    const tracks = all('.route svg').map((svg) => ({ path: $('.track', svg), mover: $('.mover', svg) }));
    function place() {
      tracks.forEach(({ path, mover }) => {
        const point = path.getPointAtLength(path.getTotalLength() * travelled);
        mover.setAttribute('cx', point.x);
        mover.setAttribute('cy', point.y);
      });
    }
    function travel(time) {
      if (!visible || still.matches) { last = 0; return; }
      if (last) {
        travelled += direction * Math.min(time - last, 100) / 1000 / laps[kmh];
        if (travelled >= 1 || travelled <= 0) { travelled = Math.min(1, Math.max(0, travelled)); direction = -direction; }
        place();
      }
      last = time;
      requestAnimationFrame(travel);
    }
    place();
    new IntersectionObserver(([entry]) => {
      const start = entry.isIntersecting && !visible;
      visible = entry.isIntersecting;
      if (start) requestAnimationFrame(travel);
    }).observe($('#route'));
    $('#speeds').addEventListener('click', (event) => {
      const button = event.target.closest('button');
      if (!button) return;
      kmh = Number(button.dataset.kmh);
      all('#speeds button').forEach((b) => b.setAttribute('aria-pressed', b === button));
      $('#routeline').textContent = `4.7\u00a0km at ${kmh}\u00a0km/h, about ${Math.round(km / kmh * 60)}\u00a0min`;
    });

    // The setup steps for the visitor's own phone.
    const pickBrand = (brand) => { $('#setup').dataset.shown = brand; };
    const agent = navigator.userAgent;
    const guess = /xiaomi|redmi|poco|miui/i.test(agent) ? 'xiaomi' : /samsung|SM-/i.test(agent) ? 'samsung' : 'other';
    $(`#brands input[value=${guess}]`).checked = true;
    pickBrand(guess);
    $('#brands').addEventListener('change', (event) => pickBrand(event.target.value));

    // Parts of a section arrive one after another, once.
    const arrive = new IntersectionObserver((entries) => {
      entries.filter((entry) => entry.isIntersecting).forEach((entry, i) => {
        entry.target.style.setProperty('--i', i);
        entry.target.classList.add('is-in');
        arrive.unobserve(entry.target);
      });
    }, { rootMargin: '0px 0px -8% 0px' });
    all('[data-reveal]').forEach((element) => arrive.observe(element));
  });
})();
