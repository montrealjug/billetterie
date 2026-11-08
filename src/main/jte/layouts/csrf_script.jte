<%-- CSRF protection of the admins' and volunteers' changes (see `SecurityConfiguration`): the token of the
     session is added to the forms posted (a hidden field) and to the scripts' requests (a header).
     Only the requests to this site get it. --%>
<script>
    (() => {
        const nativeFetch = window.fetch.bind(window);
        const safeMethods = ["GET", "HEAD", "OPTIONS", "TRACE"];
        let csrf = null;
        const csrfReady = nativeFetch("/admin/csrf", { credentials: "same-origin" })
            .then(response => response.json())
            .then(token => {
                csrf = token;
                document.querySelectorAll("form").forEach(addToken);
                return token;
            });
        const sameOrigin = url => new URL(url, window.location.href).origin === window.location.origin;

        function addToken(form) {
            if (!csrf || (form.getAttribute("method") || "get").toLowerCase() !== "post") {
                return;
            }
            let input = form.querySelector('input[name="' + csrf.parameterName + '"]');
            if (!input) {
                input = document.createElement("input");
                input.type = "hidden";
                input.name = csrf.parameterName;
                form.prepend(input);
            }
            input.value = csrf.token;
        }

        window.fetch = async (input, init = {}) => {
            const request = input instanceof Request ? input : null;
            const method = (init.method || (request ? request.method : "GET")).toUpperCase();
            if (safeMethods.includes(method) || !sameOrigin(request ? request.url : input)) {
                return nativeFetch(input, init);
            }
            const token = await csrfReady;
            const headers = new Headers(init.headers || (request ? request.headers : undefined));
            headers.set(token.headerName, token.token);
            return nativeFetch(input, { ...init, headers });
        };

        // a form posted before the token arrived waits for it
        document.addEventListener("submit", event => {
            const form = event.target;
            if ((form.getAttribute("method") || "get").toLowerCase() !== "post") {
                return;
            }
            if (csrf) {
                addToken(form);
                return;
            }
            event.preventDefault();
            event.stopImmediatePropagation();
            csrfReady.then(() => {
                addToken(form);
                form.requestSubmit(event.submitter);
            });
        }, true);
    })();
</script>
