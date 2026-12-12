/*
 * Inkwell Books page behaviour. No inline handlers anywhere (the CSP forbids them):
 * elements opt in with data attributes instead.
 *
 *   data-nav-toggle        button that opens/closes the mobile menu
 *   data-confirm="text"    on a <form>: ask in a dialog before submitting (data-confirm-ok,
 *                          data-confirm-title and data-confirm-tone="danger" style the dialog)
 *   (every POST form)      shows a busy spinner on its button and ignores a second press
 *   data-dismiss           button inside an .alert: hides it (Escape closes the newest toast)
 *   data-autodismiss[=ms]  .alert that closes itself after 6 s or the given time (paused on hover or focus)
 *   data-print             button that prints the page (receipts)
 *   "/" key                jumps to the catalogue search box
 *   data-autosubmit        on a <select> or checkbox: submit its form on change
 *   data-role-select       radios or a select holding the chosen role; fields with
 *                          data-show-for="publisher" (comma list, or "all"/"none") show only
 *                          for those roles, and data-required-for makes an input required then
 */
(function () {
    "use strict";

    // Lets the CSS collapse the mobile menu only when this script can open it again
    document.documentElement.classList.add("js");

    function onReady(fn) {
        if (document.readyState !== "loading") fn();
        else document.addEventListener("DOMContentLoaded", fn);
    }

    function initNav() {
        var toggle = document.querySelector("[data-nav-toggle]");
        var nav = toggle && document.getElementById(toggle.getAttribute("aria-controls"));
        if (!nav) return;

        function setOpen(open) {
            nav.classList.toggle("is-open", open);
            toggle.setAttribute("aria-expanded", String(open));
        }

        toggle.addEventListener("click", function () {
            setOpen(toggle.getAttribute("aria-expanded") !== "true");
        });
        document.addEventListener("keydown", function (e) {
            if (e.key === "Escape" && nav.classList.contains("is-open")) {
                setOpen(false);
                toggle.focus();
            }
        });
    }

    // ---- Confirmation dialog ----
    // Forms with data-confirm open a styled <dialog> first. data-confirm-ok sets the button text
    // ("Delete", "Buy now"); data-confirm-tone="danger" makes it red. Falls back to confirm()
    // in browsers without <dialog>.
    var confirmDialog = null;

    function buildConfirmDialog() {
        var dialog = document.createElement("dialog");
        dialog.className = "confirm-dialog";
        dialog.setAttribute("aria-labelledby", "confirm-title");
        dialog.setAttribute("aria-describedby", "confirm-message");
        dialog.innerHTML =
            '<form method="dialog" class="confirm-inner">' +
            '  <span class="confirm-icon" aria-hidden="true"><i class="fa-solid fa-question"></i></span>' +
            '  <h2 id="confirm-title" class="confirm-title">Are you sure?</h2>' +
            '  <p id="confirm-message" class="confirm-message"></p>' +
            '  <div class="confirm-actions">' +
            '    <button type="submit" value="cancel" class="btn btn-secondary">Cancel</button>' +
            '    <button type="submit" value="ok" class="btn btn-primary confirm-ok">Confirm</button>' +
            '  </div>' +
            '</form>';
        document.body.appendChild(dialog);
        // A click on the dark backdrop (outside the box) cancels
        dialog.addEventListener("click", function (e) {
            if (e.target === dialog) dialog.close("cancel");
        });
        return dialog;
    }

    function askToConfirm(form, onConfirm) {
        var message = form.getAttribute("data-confirm");
        if (typeof HTMLDialogElement !== "function") {
            if (window.confirm(message)) onConfirm();
            return;
        }
        confirmDialog = confirmDialog || buildConfirmDialog();
        var danger = form.getAttribute("data-confirm-tone") === "danger";
        var ok = confirmDialog.querySelector(".confirm-ok");
        confirmDialog.querySelector(".confirm-message").textContent = message;
        confirmDialog.querySelector(".confirm-title").textContent = form.getAttribute("data-confirm-title") || "Are you sure?";
        confirmDialog.querySelector(".confirm-icon i").className = "fa-solid " + (danger ? "fa-trash" : "fa-question");
        confirmDialog.classList.toggle("is-danger", danger);
        ok.textContent = form.getAttribute("data-confirm-ok") || "Confirm";
        ok.classList.toggle("btn-danger", danger);
        ok.classList.toggle("btn-primary", !danger);

        var opener = document.activeElement;
        confirmDialog.returnValue = "";
        confirmDialog.addEventListener("close", function handler() {
            confirmDialog.removeEventListener("close", handler);
            if (confirmDialog.returnValue === "ok") onConfirm();
            else if (opener && opener.focus) opener.focus();
        });
        confirmDialog.showModal();
        // Safer default: focus Cancel, so pressing Enter by accident does nothing destructive
        confirmDialog.querySelector('button[value="cancel"]').focus();
    }

    function initConfirm() {
        document.addEventListener("submit", function (e) {
            var form = e.target;
            if (!form.hasAttribute || !form.hasAttribute("data-confirm")) return;
            if (form.dataset.confirmed === "true") {
                delete form.dataset.confirmed;
                return;
            }
            e.preventDefault();
            var submitter = e.submitter || null;
            askToConfirm(form, function () {
                form.dataset.confirmed = "true";
                if (form.requestSubmit) form.requestSubmit(submitter);
                else form.submit();
            });
        });
    }

    // ---- Busy state ----
    // After a POST form is sent, its button shows a spinner and further presses are ignored,
    // so slow connections can't cause double checkouts or double deletes.
    function initBusyForms() {
        document.addEventListener("submit", function (e) {
            var form = e.target;
            if (e.defaultPrevented || (form.method || "").toLowerCase() !== "post") return;
            if (form.dataset.busy === "true") {
                e.preventDefault();
                return;
            }
            form.dataset.busy = "true";
            var button = e.submitter || form.querySelector('button[type="submit"], button:not([type])');
            if (button) {
                button.classList.add("is-busy");
                button.setAttribute("aria-disabled", "true");
                button.setAttribute("aria-busy", "true");
            }
        });
        // Coming back with the Back button can restore a page from cache: make its buttons usable again
        window.addEventListener("pageshow", function (e) {
            if (!e.persisted) return;
            document.querySelectorAll("form[data-busy]").forEach(function (form) { delete form.dataset.busy; });
            document.querySelectorAll(".is-busy").forEach(function (b) {
                b.classList.remove("is-busy");
                b.removeAttribute("aria-disabled");
                b.removeAttribute("aria-busy");
            });
        });
    }

    var TOAST_TIME = 6000;
    var reducedMotion = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

    function dismissAlert(alert) {
        if (!alert || alert.classList.contains("is-leaving")) return;
        var container = alert.parentElement;
        var finish = function () {
            alert.remove();
            if (container && container.classList.contains("alerts") && !container.querySelector(".alert")) {
                container.remove();
            }
        };
        if (reducedMotion) { finish(); return; }
        alert.classList.add("is-leaving");
        setTimeout(finish, 220);
    }

    // Success messages close themselves; hovering or focusing the toast pauses the countdown.
    // data-autodismiss can hold a time in ms (longer when the toast offers Undo).
    function autoDismiss(alert) {
        var time = parseInt(alert.getAttribute("data-autodismiss"), 10) || TOAST_TIME;
        var remaining = time;
        var started = 0;
        var timer = null;
        alert.style.setProperty("--toast-time", time + "ms");
        function start() {
            started = Date.now();
            timer = setTimeout(function () { dismissAlert(alert); }, remaining);
            alert.classList.remove("is-paused");
        }
        function pause() {
            if (timer === null) return;
            clearTimeout(timer);
            timer = null;
            remaining = Math.max(1000, remaining - (Date.now() - started));
            alert.classList.add("is-paused");
        }
        alert.addEventListener("mouseenter", pause);
        alert.addEventListener("focusin", pause);
        alert.addEventListener("mouseleave", function () { if (!alert.contains(document.activeElement)) start(); });
        alert.addEventListener("focusout", function (e) { if (!alert.contains(e.relatedTarget)) start(); });
        start();
    }

    function initDismiss() {
        document.addEventListener("click", function (e) {
            var button = e.target.closest("[data-dismiss]");
            if (button) dismissAlert(button.closest(".alert"));
        });
        document.addEventListener("keydown", function (e) {
            if (e.key !== "Escape") return;
            var open = document.querySelectorAll(".alerts .alert");
            if (open.length) dismissAlert(open[open.length - 1]);
        });
        document.querySelectorAll(".alerts .alert[data-autodismiss]").forEach(autoDismiss);
    }

    // data-print buttons print the page (receipts); print styles hide the site chrome
    function initPrint() {
        document.addEventListener("click", function (e) {
            if (e.target.closest("[data-print]")) window.print();
        });
    }

    // Press "/" anywhere (outside a text field) to jump to the catalogue search,
    // as on many shops and docs sites. On pages without the search box it opens Browse.
    function initSearchShortcut() {
        document.addEventListener("keydown", function (e) {
            if (e.key !== "/" || e.ctrlKey || e.metaKey || e.altKey) return;
            var t = e.target;
            if (t.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName)) return;
            if (document.querySelector("dialog[open]")) return;
            e.preventDefault();
            var search = document.getElementById("q");
            if (search) {
                search.focus();
                search.select();
            } else {
                var browse = document.querySelector('a.nav-link[href$="/books"]');
                if (browse) window.location.href = browse.href + "#q";
            }
        });
        if (window.location.hash === "#q") {
            var q = document.getElementById("q");
            if (q) q.focus();
        }
    }

    function initAutosubmit() {
        document.querySelectorAll("[data-autosubmit]").forEach(function (select) {
            select.addEventListener("change", function () {
                var form = select.form;
                if (!form) return;
                if (form.requestSubmit) form.requestSubmit();
                else form.submit();
            });
        });
    }

    function initRoleFields() {
        document.querySelectorAll("form").forEach(function (form) {
            var source = form.querySelector("[data-role-select]");
            var targets = form.querySelectorAll("[data-show-for]");
            if (!targets.length) return;

            function selectedRole() {
                if (!source) return "";
                if (source.tagName === "SELECT") return source.value;
                var checked = source.querySelector("input:checked");
                return checked ? checked.value : "";
            }

            function update() {
                var role = selectedRole();
                targets.forEach(function (field) {
                    var roles = field.getAttribute("data-show-for");
                    var show = roles === "all" || (roles !== "none" && roles.split(",").indexOf(role) !== -1);
                    field.hidden = !show;
                    field.querySelectorAll("[data-required-for]").forEach(function (input) {
                        input.required = show;
                    });
                });
            }

            if (source) source.addEventListener("change", update);
            update();
        });
    }

    onReady(function () {
        initNav();
        initConfirm();
        initBusyForms();
        initDismiss();
        initAutosubmit();
        initPrint();
        initSearchShortcut();
        initRoleFields();
    });
})();
