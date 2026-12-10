// The replay page with scripts (#26, #29 follow-up). Without this, every
// position is a link and the server draws the board. With it, a gchessboard
// takes the drawn board's place and the buttons, the move table and the
// arrow keys step through the game without reloading: the positions all
// came with the page (#replay-steps), and the address follows along.

const data = document.getElementById('replay-steps');
const figure = document.querySelector('.board-figure');

if (data && figure && window.customElements && customElements.get('g-chess-board')) {
  const steps = JSON.parse(data.textContent);
  const last = steps.length - 1;
  const params = new URLSearchParams(window.location.search);
  const flip = params.get('flip') === 'true';
  // The drawn board's top-left square says which way it faces.
  const corner = figure.querySelector('rect[data-square]');
  const orientation = corner && corner.dataset.square === 'h1' ? 'black' : 'white';
  let ply = Math.max(0, Math.min(Number(params.get('ply')) || 0, last));

  const board = document.createElement('g-chess-board');
  board.setAttribute('orientation', orientation);
  board.setAttribute('coordinates', 'inside');
  board.setAttribute('fen', steps[ply].placement);
  // Only to look at: the caption below says the position in words, so screen
  // readers skip the board's own table of 64 squares.
  board.setAttribute('aria-hidden', 'true');
  figure.insertBefore(board, figure.querySelector('figcaption'));
  figure.classList.add('enhanced');

  const status = figure.querySelector('[role="status"]');
  const note = figure.querySelector('.move-note');
  const controls = document.querySelector('.replay-controls');
  const box = document.querySelector('.moves-box');

  function address(to) {
    return window.location.pathname + '?ply=' + to + (flip ? '&flip=true' : '');
  }

  // The last move's two squares, tinted, and how good it was as a badge on
  // the square it reached, through gchessboard's square slots.
  function mark(step) {
    board.querySelectorAll('.board-mark, .board-badge').forEach(function (old) { old.remove(); });
    [step.from, step.to].filter(Boolean).forEach(function (square) {
      const tint = document.createElement('div');
      tint.slot = square;
      tint.className = 'board-mark';
      board.appendChild(tint);
    });
    if (step.to && step.sign) {
      const badge = document.createElement('div');
      badge.slot = step.to;
      badge.className = 'board-badge ' + step.quality;
      badge.textContent = step.sign;
      board.appendChild(badge);
    }
  }

  function link(text, key, to) {
    return '<a class="button secondary" href="' + address(to) + '" data-key="' + key + '" data-ply="' + to + '">' + text + '</a>';
  }

  function drawControls() {
    const flipTo = window.location.pathname + '?ply=' + ply + (flip ? '' : '&flip=true');
    controls.innerHTML = (ply > 0 ? link('First', 'first', 0) + link('Previous', 'prev', ply - 1) : '')
      + (ply < last ? link('Next', 'next', ply + 1) + link('Last', 'last', last) : '')
      + '<a class="button secondary flip" href="' + flipTo + '">Flip the board</a>';
  }

  function go(to) {
    ply = Math.max(0, Math.min(to, last));
    const step = steps[ply];
    board.fen = step.placement;
    mark(step);
    status.textContent = step.description;
    note.textContent = step.note || '';
    document.querySelectorAll('.moves a[aria-current]').forEach(function (a) { a.removeAttribute('aria-current'); });
    const current = document.querySelector('.moves a[data-ply="' + ply + '"]');
    if (current) {
      current.setAttribute('aria-current', 'step');
      // Into view inside the scoresheet's own box, not the whole page.
      const top = current.getBoundingClientRect().top - box.getBoundingClientRect().top + box.scrollTop;
      if (top < box.scrollTop + 40 || top > box.scrollTop + box.clientHeight - current.offsetHeight) {
        box.scrollTop = top - box.clientHeight / 2;
      }
    }
    drawControls();
    history.replaceState(null, '', address(ply));
  }

  document.addEventListener('click', function (event) {
    const target = event.target.closest('a[data-ply]');
    if (!target || event.ctrlKey || event.metaKey || event.shiftKey || event.button !== 0) {
      return;  // a new tab or window still gets the plain link
    }
    event.preventDefault();
    go(Number(target.dataset.ply));
  });

  document.addEventListener('keydown', function (event) {
    // Don't take keys from a form field, or from a shortcut with Ctrl, Alt or Cmd.
    if (event.target.closest('input, select, textarea') || event.ctrlKey || event.altKey || event.metaKey) {
      return;
    }
    const to = { ArrowLeft: ply - 1, ArrowRight: ply + 1, Home: 0, End: last }[event.key];
    if (to !== undefined) {
      event.preventDefault();
      go(to);
    }
  });

  go(ply);  // marks the last move and brings it into view in the scoresheet
}
