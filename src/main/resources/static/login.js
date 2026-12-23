// Explains why the student is seeing the sign-in page, based on the end of the address.
const message = document.getElementById('message');
const reason = new URLSearchParams(location.search);

if (reason.has('refused')) {
  message.textContent =
    'That sign-in did not work. Use your school Google account, not a personal one.';
  message.hidden = false;
} else if (reason.has('signed-out')) {
  message.textContent = 'You are signed out.';
  message.hidden = false;
}
