"use strict";

const trip = document.querySelector('#trip');
const preview = document.querySelector('#preview');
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

trip.addEventListener('reset', () => { styleError.textContent = ''; });
styles.forEach(box => box.addEventListener('change', () => { styleError.textContent = ''; }));

trip.addEventListener('submit', event => {
  if (!styles.some(box => box.checked)) {
    event.preventDefault();
    styleError.textContent = '여행 스타일을 하나 이상 선택해 주세요.';
    styles[0].focus();
    return;
  }
  // 실제 POST 처리를 연결할 때는 form의 data-preview만 false로 바꿉니다.
  if (trip.dataset.preview !== 'true') return;
  event.preventDefault();
  const data = new FormData(trip);
  const start = new Date(data.get('startDate') + 'T12:00:00');
  const end = new Date(start);
  const days = Number(data.get('days'));
  end.setDate(end.getDate() + days - 1);
  const display = date => date.toLocaleDateString('ko-KR', {
    year: 'numeric', month: 'long', day: 'numeric'
  });
  const period = days === 1 ? display(start) : display(start) + ' ~ ' + display(end);
  const budget = data.get('budgetJpy');
  document.querySelector('#where').textContent = data.get('destination');
  document.querySelector('#period').textContent = period + ' (' + days + '일)';
  document.querySelector('#party').textContent = data.get('people') + '명';
  document.querySelector('#interests').textContent = data.getAll('styles').join(', ');
  document.querySelector('#amount').textContent = budget === '' ? '미정' : Number(budget).toLocaleString('ko-KR') + '엔';
  preview.showModal();
});
document.querySelector('#close').addEventListener('click', () => preview.close());
