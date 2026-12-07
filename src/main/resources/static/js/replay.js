// The arrow keys for the replay page (#26). Everything works without this:
// each position is a link. This only follows the right link on a key press.
document.addEventListener('keydown', function (event) {
  // Don't take keys from a form field, or from a shortcut with Ctrl, Alt or Cmd.
  if (event.target.closest('input, select, textarea') || event.ctrlKey || event.altKey || event.metaKey) {
    return;
  }
  var key = { ArrowLeft: 'prev', ArrowRight: 'next', Home: 'first', End: 'last' }[event.key];
  var link = key && document.querySelector('a[data-key="' + key + '"]');
  if (link) {
    event.preventDefault();
    window.location.href = link.href;
  }
});
