// PeopleDesk shared behaviour (no frameworks needed beyond Bootstrap).
(function () {
  'use strict';

  // Mobile sidebar toggle
  var toggle = document.getElementById('sidebarToggle');
  var sidebar = document.getElementById('sidebar');
  if (toggle && sidebar) {
    toggle.addEventListener('click', function () { sidebar.classList.toggle('open'); });
  }

  // Bootstrap client-side validation (the server validates again)
  document.querySelectorAll('form.needs-validation').forEach(function (form) {
    form.addEventListener('submit', function (event) {
      var pw = form.querySelector('[data-match]');
      if (pw) {
        var other = form.querySelector(pw.getAttribute('data-match'));
        pw.setCustomValidity(other && pw.value !== other.value ? 'Passwords do not match' : '');
      }
      if (!form.checkValidity()) {
        event.preventDefault();
        event.stopPropagation();
      }
      form.classList.add('was-validated');
    }, false);
  });

  // Confirmation dialogs: <form data-confirm="Are you sure?">
  document.querySelectorAll('form[data-confirm]').forEach(function (form) {
    form.addEventListener('submit', function (event) {
      if (!window.confirm(form.getAttribute('data-confirm'))) event.preventDefault();
    });
  });

  // Show / hide password: <button data-toggle-password="#inputId">
  document.querySelectorAll('[data-toggle-password]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var input = document.querySelector(btn.getAttribute('data-toggle-password'));
      if (!input) return;
      var show = input.type === 'password';
      input.type = show ? 'text' : 'password';
      btn.querySelector('i').className = show ? 'bi bi-eye-slash' : 'bi bi-eye';
    });
  });

  // Leave decision: rejecting needs a comment
  document.querySelectorAll('button[data-require-comment]').forEach(function (btn) {
    btn.addEventListener('click', function (event) {
      var field = btn.form.querySelector('[name=comment]');
      if (field && !field.value.trim()) {
        event.preventDefault();
        field.focus();
        field.classList.add('is-invalid');
      }
    });
  });
})();

// Payroll generate form: show only the fields that match the chosen scope
(function () {
  var scope = document.getElementById('scope');
  if (!scope) return;
  function update() {
    document.querySelectorAll('[data-show-when-scope]').forEach(function (el) {
      el.classList.toggle('d-none', el.getAttribute('data-show-when-scope') !== scope.value);
    });
  }
  scope.addEventListener('change', update);
  update();
})();

// Email / mobile ownership check: <input data-verify-channel="EMAIL|SMS" data-verified-value="(already verified value)">
// Adds "Send code" + "Verify" buttons. The form cannot be submitted with an unverified value (the server checks again).
(function () {
  'use strict';
  function meta(name) { var m = document.querySelector('meta[name="' + name + '"]'); return m ? m.content : ''; }
  function post(url, data) {
    var headers = { 'Content-Type': 'application/x-www-form-urlencoded', 'Accept': 'application/json' };
    headers[meta('_csrf_header') || 'X-CSRF-TOKEN'] = meta('_csrf');
    return fetch(url, { method: 'POST', headers: headers, body: new URLSearchParams(data), credentials: 'same-origin' })
      .then(function (r) { if (!r.ok) throw new Error('request failed'); return r.json(); });
  }

  document.querySelectorAll('input[data-verify-channel]').forEach(function (input) {
    var channel = input.getAttribute('data-verify-channel');
    var original = (input.getAttribute('data-verified-value') || '').trim();
    var verifiedFor = original || null;

    var box = document.createElement('div');
    box.className = 'verify-box mt-2 d-flex flex-wrap align-items-center gap-2';
    box.innerHTML =
      '<button type="button" class="btn btn-sm btn-outline-primary" data-act="send">Send code</button>' +
      '<span class="d-none align-items-center gap-2" data-role="code">' +
      '<input class="form-control form-control-sm" style="width:130px" maxlength="6" inputmode="numeric" autocomplete="one-time-code" placeholder="6-digit code" aria-label="Verification code">' +
      '<button type="button" class="btn btn-sm btn-primary" data-act="verify">Verify</button></span>' +
      '<span class="small" data-role="status"></span>';
    input.insertAdjacentElement('afterend', box);

    var sendBtn = box.querySelector('[data-act=send]');
    var verifyBtn = box.querySelector('[data-act=verify]');
    var codeWrap = box.querySelector('[data-role=code]');
    var codeInput = codeWrap.querySelector('input');
    var status = box.querySelector('[data-role=status]');

    function value() { return input.value.trim(); }
    function say(text, kind) { status.textContent = text; status.className = 'small ' + (kind === 'ok' ? 'text-success' : kind === 'bad' ? 'text-danger' : 'text-muted'); }
    function validFormat() {
      var v = value();
      return channel === 'EMAIL' ? /^[^@\s]+@[^@\s]+\.[^@\s]{2,}$/.test(v) : /^\+?[0-9]{10,15}$/.test(v);
    }
    function refresh() {
      var v = value();
      if (v && verifiedFor && v.toLowerCase() === verifiedFor.toLowerCase()) {
        say('\u2713 Verified', 'ok'); sendBtn.classList.add('d-none'); codeWrap.classList.add('d-none'); codeWrap.classList.remove('d-flex');
      } else {
        sendBtn.classList.remove('d-none');
        if (!v) say('', ''); else say('Not verified yet. Send a code and enter it.', '');
      }
    }
    function markVerified() { verifiedFor = value(); refresh(); }

    input.addEventListener('input', function () {
      codeWrap.classList.add('d-none'); codeWrap.classList.remove('d-flex'); codeInput.value = '';
      if (value() !== verifiedFor) verifiedFor = (value().toLowerCase() === original.toLowerCase() && original) ? original : null;
      refresh();
    });

    sendBtn.addEventListener('click', function () {
      if (!validFormat()) { say(channel === 'EMAIL' ? 'Enter a valid email address first.' : 'Enter a valid mobile number first (10 to 15 digits).', 'bad'); input.focus(); return; }
      sendBtn.disabled = true; say('Sending...', '');
      post('/verify/send', { channel: channel, target: value() }).then(function (r) {
        say(r.message, r.ok ? 'ok' : 'bad');
        if (r.ok) { codeWrap.classList.remove('d-none'); codeWrap.classList.add('d-flex'); codeInput.focus(); }
      }).catch(function () { say('Could not send the code. Please try again.', 'bad'); })
        .finally(function () { sendBtn.disabled = false; });
    });

    verifyBtn.addEventListener('click', function () {
      if (!/^\d{6}$/.test(codeInput.value.trim())) { say('Enter the 6-digit code.', 'bad'); return; }
      verifyBtn.disabled = true;
      post('/verify/check', { channel: channel, target: value(), code: codeInput.value.trim() }).then(function (r) {
        if (r.ok) markVerified(); else say(r.message, 'bad');
      }).catch(function () { say('Could not check the code. Please try again.', 'bad'); })
        .finally(function () { verifyBtn.disabled = false; });
    });

    // A form shown again after a validation error: ask the server whether this value was already verified.
    if (value() && !verifiedFor) {
      post('/verify/status', { channel: channel, target: value() }).then(function (r) { if (r.verified) markVerified(); }).catch(function () {});
    }
    refresh();

    if (input.form && !input.form.dataset.verifyHooked) {
      input.form.dataset.verifyHooked = '1';
      input.form.addEventListener('submit', function (event) {
        // A box that shows the tick is verified; anything else with a changed value is not
        var unverified = Array.prototype.filter.call(input.form.querySelectorAll('input[data-verify-channel]'), function (el) {
          var st = el.nextElementSibling && el.nextElementSibling.querySelector('[data-role=status]');
          var v = el.value.trim();
          var orig = (el.getAttribute('data-verified-value') || '').toLowerCase();
          return v && v.toLowerCase() !== orig && !(st && st.textContent.indexOf('\u2713') === 0);
        });
        if (unverified.length) {
          event.preventDefault(); event.stopImmediatePropagation();
          var first = unverified[0];
          var st2 = first.nextElementSibling.querySelector('[data-role=status]');
          st2.textContent = 'Please verify this ' + (first.getAttribute('data-verify-channel') === 'EMAIL' ? 'email address' : 'mobile number') + ' before saving.';
          st2.className = 'small text-danger';
          first.focus();
        }
      }, true);
    }
  });
})();
