// The draggable drill board (#29). The page works without this: its board
// is 64 buttons that reload the page. When scripts run, this puts a
// gchessboard in its place: drag or click a piece, its legal squares show a
// dot, and the answer comes back without reloading the whole page.

function setUp() {
  const frame = document.querySelector('.drill-frame[data-fen]');
  if (!frame || !window.customElements || !customElements.get('g-chess-board')) {
    return;
  }
  const legal = JSON.parse(frame.dataset.legal || '{}');
  const answering = Object.keys(legal).length > 0;
  const board = document.createElement('g-chess-board');
  board.setAttribute('fen', frame.dataset.fen.split(' ')[0]);
  board.setAttribute('orientation', frame.dataset.orientation);
  board.setAttribute('coordinates', 'inside');
  if (answering) {
    board.setAttribute('interactive', '');
    board.setAttribute('turn', frame.dataset.orientation);
  } else {
    // Answered, it's only to look at, and the verdict beside it says the move.
    board.setAttribute('aria-hidden', 'true');
  }
  // The answered move's two squares, tinted, as on the replay.
  (frame.dataset.marked || '').split(' ').filter(Boolean).forEach(function (square) {
    const mark = document.createElement('div');
    mark.slot = square;
    mark.className = 'board-mark';
    board.appendChild(mark);
  });

  board.addEventListener('movestart', function (event) {
    event.detail.setTargets(legal[event.detail.from] || []);
  });
  board.addEventListener('movefinished', function (event) {
    const { from, to, piece } = event.detail;
    // A pawn reaching the last rank becomes a queen, as on the button board.
    const promotion = piece.pieceType === 'pawn' && (to[1] === '8' || to[1] === '1') ? 'q' : '';
    answer(frame.dataset.here, from + to + promotion);
  });

  frame.classList.add('enhanced');
  frame.appendChild(board);
}

// Sends the answer as the button board's form would (a POST, saved and
// scheduled, #30), then puts the verdict page's main part in place of this
// one, so the header and the scroll position stay. fetch follows the
// redirect to the verdict; the address changes to it, so the back button
// returns to the question.
async function answer(here, move) {
  try {
    // The CSRF token the page carries (#32), in the header Spring expects.
    const token = document.querySelector('meta[name="_csrf"]');
    const header = document.querySelector('meta[name="_csrf_header"]');
    const headers = { Accept: 'text/html' };
    if (token && header) {
      headers[header.content] = token.content;
    }
    const response = await fetch(here, {
      method: 'POST',
      headers: headers,
      body: new URLSearchParams({ move: move })
    });
    const page = new DOMParser().parseFromString(await response.text(), 'text/html');
    document.querySelector('main').replaceWith(page.querySelector('main'));
    history.pushState({ drill: true }, '', response.url);
    setUp();
    const verdict = document.getElementById('verdict');
    if (verdict) {
      verdict.focus();
    }
  } catch (error) {
    window.location.reload();  // back to the plain page
  }
}

window.addEventListener('popstate', function () {
  window.location.reload();
});

setUp();
