'use strict';

document.addEventListener('submit', event => {
  const message = event.target.dataset.confirm;
  if (message && !window.confirm(message)) event.preventDefault();
});

function showRequestError(show) {
  const notice = document.querySelector('[data-request-error]');
  if (notice) notice.hidden = !show;
}

document.addEventListener('htmx:beforeRequest', () => showRequestError(false));
document.addEventListener('htmx:responseError', () => showRequestError(true));
document.addEventListener('htmx:sendError', () => showRequestError(true));
