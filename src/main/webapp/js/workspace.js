(function () {
    "use strict";
    if (window.pmsWorkspaceReady) return;
    window.pmsWorkspaceReady = true;

    var main = document.querySelector("main, .main-content");
    if (main) {
        main.id = main.id || "main-content";
        main.tabIndex = -1;
        var skip = document.createElement("a");
        skip.href = "#" + main.id;
        skip.className = "skip-link";
        skip.textContent = "Skip to content";
        document.body.prepend(skip);
    }
    document.querySelectorAll(".sidebar-link.active").forEach(function (link) {
        link.setAttribute("aria-current", "page");
    });
    document.querySelectorAll("[data-dismiss-notice]").forEach(function (button) {
        button.addEventListener("click", function () { button.closest(".workspace-notice").remove(); });
    });

    var feedback = document.getElementById("formFeedback");
    var projectSelect = document.querySelector('select[name="projectId"]');
    if (!feedback && projectSelect && window.location.pathname.endsWith("/tasks/create")) {
        var requestedProject = new URLSearchParams(window.location.search).get("projectId");
        if (requestedProject && Array.from(projectSelect.options).some(function (option) { return option.value === requestedProject; })) {
            projectSelect.value = requestedProject;
        }
    }
    if (feedback) {
        var form = Array.from(document.forms).find(function (candidate) {
            return candidate.method.toLowerCase() === "post" && !candidate.action.endsWith("/logout");
        });
        if (form) {
            feedback.querySelectorAll("[data-restore-field]").forEach(function (saved) {
                var field = form.elements.namedItem(saved.dataset.restoreField);
                if (!field || field.type === "hidden" || field.type === "password" || field.readOnly || field.disabled) return;
                if (field.type === "checkbox") field.checked = true;
                else field.value = saved.dataset.restoreValue;
            });
            form.prepend(feedback);
        }
        feedback.focus();
    }

    document.querySelectorAll("textarea[maxlength], input[type=text][maxlength]").forEach(function (field, index) {
        var counter = document.createElement("small");
        counter.className = "field-counter";
        counter.id = "field-counter-" + index;
        field.insertAdjacentElement("afterend", counter);
        field.setAttribute("aria-describedby", ((field.getAttribute("aria-describedby") || "") + " " + counter.id).trim());
        function update() { counter.textContent = field.value.length + " / " + field.maxLength + " characters"; }
        field.addEventListener("input", update);
        update();
    });

    document.querySelectorAll("form").forEach(function (form) {
        var start = form.elements.namedItem("startDate");
        var end = form.elements.namedItem("endDate");
        if (start && end) {
            function validateRange() {
                end.setCustomValidity(start.value && end.value && end.value < start.value
                    ? "End date must be on or after the start date." : "");
                if (start.value) end.min = start.value; else end.removeAttribute("min");
            }
            start.addEventListener("input", validateRange);
            end.addEventListener("input", validateRange);
            validateRange();
        }
        form.addEventListener("submit", function (event) {
            if (event.defaultPrevented || !form.checkValidity()) return;
            if (form.dataset.submitting === "true") { event.preventDefault(); return; }
            form.dataset.submitting = "true";
            form.setAttribute("aria-busy", "true");
            // Keep controls enabled so the browser includes their values in the request.
            form.querySelectorAll("button[type=submit]").forEach(function (button) {
                button.dataset.originalLabel = button.innerHTML;
                button.textContent = form.action.endsWith("/logout") ? "Signing out…" : "Saving…";
                button.setAttribute("aria-disabled", "true");
            });
        });
    });
    window.addEventListener("pageshow", function () {
        document.querySelectorAll("form[data-submitting]").forEach(function (form) {
            delete form.dataset.submitting;
            form.removeAttribute("aria-busy");
            form.querySelectorAll("[data-original-label]").forEach(function (button) {
                button.innerHTML = button.dataset.originalLabel;
                button.removeAttribute("aria-disabled");
            });
        });
    });

    var sidebar = document.getElementById("sidebar");
    var toggle = document.getElementById("sidebarToggle");
    var overlay = document.getElementById("sidebarOverlay");
    if (sidebar && toggle) {
        toggle.setAttribute("aria-controls", "sidebar");
        var mobile = window.matchMedia("(max-width: 800px)");
        var wasOpen = false;
        function syncNavigation() {
            var open = mobile.matches && sidebar.classList.contains("open");
            sidebar.inert = mobile.matches && !open;
            toggle.setAttribute("aria-expanded", String(open));
            document.body.classList.toggle("navigation-open", open);
            if (main) main.inert = open;
            if (open && !wasOpen) {
                var firstLink = sidebar.querySelector("a");
                if (firstLink) firstLink.focus();
            }
            if (!open && wasOpen) toggle.focus();
            wasOpen = open;
        }
        new MutationObserver(syncNavigation).observe(sidebar, { attributes: true, attributeFilter: ["class"] });
        mobile.addEventListener("change", syncNavigation);
        document.addEventListener("keydown", function (event) {
            if (!wasOpen) return;
            if (event.key === "Escape") {
                sidebar.classList.remove("open");
                if (overlay) overlay.classList.remove("visible");
            }
            if (event.key === "Tab") {
                var items = Array.from(sidebar.querySelectorAll("a[href], button:not([disabled])"));
                var first = items[0], last = items[items.length - 1];
                if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
                else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
            }
        });
        syncNavigation();
    }

    var boardSearch = document.getElementById("boardSearch");
    if (boardSearch) {
        var boardCards = Array.from(document.querySelectorAll(".kanban-card"));
        boardSearch.addEventListener("input", function () {
            var term = boardSearch.value.trim().toLowerCase();
            var count = 0;
            boardCards.forEach(function (card) {
                var matches = card.querySelector("h3").textContent.toLowerCase().includes(term)
                    || card.querySelector(".kanban-task-id").textContent.toLowerCase().includes(term);
                card.hidden = !matches;
                if (matches) count++;
            });
            document.getElementById("boardSearchResult").textContent = count + " of " + boardCards.length + " tasks shown";
            document.getElementById("boardNoResults").hidden = count !== 0 || boardCards.length === 0;
        });
    }
})();
