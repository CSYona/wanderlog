"use strict";

const trip = document.querySelector('#trip');
const styles = Array.from(trip.querySelectorAll('input[name="styles"]'));
const styleError = document.querySelector('#styleError');

// 기간과 인원에 초기값을 지정하고 허용 범위에 따라 버튼을 켜고 끕니다.
for (const group of trip.querySelectorAll('.counter')) {
  const field = group.querySelector('input');
  const [minus, plus] = group.querySelectorAll('button');
  if (!field.value) field.defaultValue = field.id === 'days' ? '3' : '2';
  function update() {
    minus.disabled = field.valueAsNumber <= Number(field.min);
    plus.disabled = field.valueAsNumber >= Number(field.max);
    field.style.width = Math.min(11, Math.max(1, field.value.length) + 0.3) + 'ch';
  }
  for (const button of [minus, plus]) {
    button.addEventListener('click', () => {
      if (!field.value) field.value = field.min;
      else if (button.dataset.step === '1') field.stepUp();
      else field.stepDown();
      update();
    });
  }
  field.addEventListener('input', update);
  trip.addEventListener('reset', () => requestAnimationFrame(update));
  update();
}

// 사용자가 화면에서 입력을 바꾸면 기존 일정의 재생성 버튼을 잠근다.
const progress = document.querySelector('#progress');
let busy = false;
const conditions = (source = trip) => JSON.stringify(Array.from(new FormData(source))
    .filter(([name]) => ['destination','startDate','people','days','budgetJpy','styles'].includes(name)));
const submitted = conditions();
function syncControls() {
  const changed = document.querySelector('#changed');
  if (!changed) return;
  changed.hidden = conditions() === submitted;
  for (const button of document.querySelectorAll('#results button')) {
    button.disabled = busy || !changed.hidden;
  }
}
function setBusy(active, message) {
  busy = active;
  document.querySelector('#progressText').textContent = message || '';
  progress.hidden = !active;
  trip.setAttribute('aria-busy', String(active));
  trip.querySelector('[type=submit]').disabled = active;
  trip.querySelector('[type=reset]').disabled = active;
  syncControls();
}

function moveTo(element) {
  if (!element) return;
  element.focus({preventScroll: true});
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  element.scrollIntoView({behavior: reduce ? 'instant' : 'smooth', block: 'start'});
}

trip.addEventListener('input', syncControls);
trip.addEventListener('change', syncControls);
trip.addEventListener('click', () => requestAnimationFrame(syncControls));
trip.addEventListener('reset', event => {
  if (busy) { event.preventDefault(); return; }
  styleError.textContent = '';
  if (document.querySelector('#results') || document.querySelector('.form-errors')) {
    event.preventDefault();
    // 서버가 채워 준 폼에서 reset()을 호출하면 원래 제출했던 값으로 되돌아간다.
    window.location.assign(new URL('./', trip.action));
  }
});
styles.forEach(box => box.addEventListener('change', () => { styleError.textContent = ''; }));

// 재생성만 비동기로 처리한다. 정상적으로 받은 결과가 있을 때만 화면을 교체한다.
async function refreshPanel(form) {
  const old = document.querySelector('#results');
  try {
    const response = await fetch(form.action, {
      method: 'POST', body: new URLSearchParams(new FormData(form)),
      credentials: 'same-origin', signal: AbortSignal.timeout(160000)
    });
    if (!response.ok) throw new Error('response');
    const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
    const next = doc.querySelector('#results');
    const ticket = doc.querySelector('#trip input[name=ticket]');
    if (!next || !ticket) throw new Error('expired');
    // 다른 탭에서 제출한 여행은 현재 조건과 섞지 않는다.
    if (conditions(doc.querySelector('#trip')) !== submitted) {
      throw new Error('expired');
    }
    trip.querySelector('input[name=ticket]').value = ticket.value;
    old.replaceWith(next);
    moveTo(next.querySelector('.message[role=status]') ? next :
        document.getElementById(next.dataset.focus) || next);
  } catch (error) {
    const warning = document.querySelector('#networkError');
    warning.hidden = false;
    warning.textContent = error.message === 'expired'
      ? '현재 세션이 바뀌었어요. 이 화면의 이전 결과를 유지했어요. 입력 조건을 확인하고 새로고침해 주세요.'
      : '응답을 받지 못해 이전 결과를 유지했어요. 연결을 확인한 뒤 새로고침해 주세요.';
    moveTo(warning);
  } finally {
    setBusy(false);
  }
}

document.addEventListener('submit', event => {
  const form = event.target;
  if (busy || (form !== trip && conditions() !== submitted)) {
    event.preventDefault();
    syncControls();
    return;
  }
  if (form === trip && !styles.some(box => box.checked)) {
    event.preventDefault();
    styleError.textContent = '여행 스타일을 하나 이상 선택해 주세요.';
    styles[0].focus();
    return;
  }
  setBusy(true, form.dataset.pending);
  if (form.classList.contains('retry')) {
    event.preventDefault();
    refreshPanel(form);
  }
});
window.addEventListener('pageshow', () => setBusy(false));
const results = document.querySelector('#results');
if (results && !window.location.hash) {
  moveTo(document.getElementById(results.dataset.focus) || results);
} else if (!results) {
  moveTo(document.querySelector('.form-errors, #trip .message[role=alert]'));
}
