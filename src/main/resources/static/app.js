
(() => {
    const $ = (id) => document.getElementById(id);

    const state = {
        token: sessionStorage.getItem('lifeos_token') || '',
        user: null,
        documents: [],
        selectedId: null
    };

    const api = async (path, options = {}) => {
        const headers = new Headers(options.headers || {});

        if (state.token) {
            headers.set('Authorization', `Bearer ${state.token}`);
        }

        if (
            options.body &&
            !(options.body instanceof FormData) &&
            !headers.has('Content-Type')
        ) {
            headers.set('Content-Type', 'application/json');
        }

        let response;

        try {
            response = await fetch(path, { ...options, headers });
        } catch {
            throw new Error(
                'Could not reach LifeOS server. Check that the application is running and your internet connection is available.'
            );
        }

        const raw = await response.text();
        let data = null;

        try {
            data = raw ? JSON.parse(raw) : null;
        } catch {
            data = raw;
        }

        if (!response.ok) {
            const message =
                (data &&
                    typeof data === 'object' &&
                    (data.message || data.error || data.detail)) ||
                (typeof data === 'string' && data) ||
                `Request failed (${response.status})`;

            if (response.status === 401 && state.token) {
                signOut(false);
            }

            throw new Error(message);
        }

        return data;
    };

    const showMessage = (id, message, type = 'danger') => {
        const el = $(id);
        if (!el) return;

        el.className = `alert alert-${type} mt-3 mb-0`;
        el.textContent = message;
        el.classList.remove('d-none');
    };

    const clearMessage = (id) => {
        const el = $(id);
        if (el) el.classList.add('d-none');
    };

    const setBusy = (form, busy) => {
        if (!form) return;

        const button = form.querySelector('button[type="submit"]');
        if (!button) return;

        button.disabled = busy;

        const spinner = button.querySelector('.spinner-border');
        if (spinner) {
            spinner.classList.toggle('d-none', !busy);
        }
    };

    const setButtonBusy = (button, busy, idleHtml, busyHtml) => {
        if (!button) return;

        if (busy) {
            button.dataset.idleHtml = idleHtml;
            button.disabled = true;
            button.innerHTML = busyHtml;
        } else {
            button.disabled = false;
            button.innerHTML = button.dataset.idleHtml || idleHtml;
            delete button.dataset.idleHtml;
        }
    };

    const escapeHtml = (value) =>
        String(value ?? '').replace(/[&<>"']/g, (c) => ({
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            '"': '&quot;',
            "'": '&#39;'
        }[c]));

    const formatSize = (bytes) =>
        bytes < 1024
            ? `${bytes} B`
            : bytes < 1024 * 1024
                ? `${(bytes / 1024).toFixed(1)} KB`
                : `${(bytes / 1024 / 1024).toFixed(2)} MB`;

    function showAuth(tab = 'login') {
        $('authView').classList.remove('d-none');
        $('appView').classList.add('d-none');
        $('logoutBtn').classList.add('d-none');
        $('navUser').textContent = '';
        $('adminNavBtn').classList.add('d-none');

        const login = tab === 'login';

        $('loginForm').classList.toggle('d-none', !login);
        $('registerForm').classList.toggle('d-none', login);
        $('showLogin').classList.toggle('active', login);
        $('showRegister').classList.toggle('active', !login);

        clearMessage('authMessage');
    }

    function showApp() {
        $('authView').classList.add('d-none');
        $('appView').classList.remove('d-none');
        $('logoutBtn').classList.remove('d-none');

        $('navUser').textContent =
            state.user?.name || state.user?.email || 'Signed in';

        renderDocuments();
    }

    function signOut(show = true) {
        $('adminView').classList.add('d-none');
        $('workspaceView').classList.remove('d-none');
        state.token = '';
        state.user = null;
        state.documents = [];
        state.selectedId = null;

        sessionStorage.removeItem('lifeos_token');

        if (show) {
            showMessage('authMessage', 'You have signed out.', 'success');
        }

        showAuth('login');
    }

    function renderDocuments() {
        // $('documentCount').textContent = state.documents.length;

        $('emptyLibrary').classList.toggle(
            'd-none',
            state.documents.length > 0
        );

        $('documentList').innerHTML = state.documents.map((doc) => {
            const selected = doc.documentId === state.selectedId;
            const created = doc.createdAt
                ? new Date(doc.createdAt).toLocaleDateString()
                : 'Recently added';

            return `
        <button type="button"
          class="document-item text-start ${selected ? 'selected' : ''}"
          data-doc-id="${escapeHtml(doc.documentId)}">

          <span class="doc-icon">
            <i class="bi bi-file-earmark-pdf"></i>
          </span>

          <span class="flex-grow-1 min-w-0">
            <span class="doc-name d-block">
              ${escapeHtml(doc.fileName || 'Untitled PDF')}
            </span>

            <span class="doc-meta d-block">
              ${escapeHtml(formatSize(Number(doc.fileSize || 0)))}
              · ${escapeHtml(created)}
              · ${escapeHtml(doc.status || 'UPLOADED')}
            </span>
          </span>

          ${selected
                ? '<i class="bi bi-check-circle-fill selected-check"></i>'
                : ''}
        </button>
      `;
        }).join('');

        $('documentList').querySelectorAll('[data-doc-id]').forEach((button) => {
            button.addEventListener('click', () => {
                selectDocument(button.dataset.docId);
            });
        });

        const selected = state.documents.find(
            (doc) => doc.documentId === state.selectedId
        );

        $('documentActions').classList.toggle('d-none', !selected);
        $('selectedBadge').textContent = selected
            ? selected.fileName
            : 'No document selected';

        if (!selected) {
            $('summaryPanel').classList.add('d-none');
            $('textPanel').classList.add('d-none');
            $('answerBox').classList.add('d-none');
        }
    }

    function selectDocument(id) {
        state.selectedId = id;

        $('summaryPanel').classList.add('d-none');
        $('textPanel').classList.add('d-none');
        $('answerBox').classList.add('d-none');

        clearMessage('documentMessage');
        clearMessage('questionMessage');

        renderDocuments();
    }

    async function loadMe() {
        try {
            state.user = await api('/api/v1/users/me');
            updateAdminAccess();
            showApp();
        } catch {
            signOut(false);
        }
    }

    async function loadDocuments() {
        try {
            const docs = await api('/api/v1/documents');

            state.documents = Array.isArray(docs) ? docs : [];

            if (
                !state.documents.some(
                    (doc) => doc.documentId === state.selectedId
                )
            ) {
                state.selectedId = state.documents[0]?.documentId || null;
            }

            renderDocuments();
        } catch (error) {
            showMessage(
                'documentMessage',
                `Could not load your library: ${error.message}. You can still upload a PDF.`,
                'warning'
            );
        }
    }

    $('showLogin').addEventListener('click', () => showAuth('login'));
    $('showRegister').addEventListener('click', () => showAuth('register'));
    $('logoutBtn').addEventListener('click', () => signOut());
    // $('refreshDocsBtn').addEventListener('click', loadDocuments);

    // LOGIN
    $('loginForm').addEventListener('submit', async (event) => {
        event.preventDefault();

        const form = event.currentTarget;
        clearMessage('authMessage');
        setBusy(form, true);

        try {
            const result = await api('/api/v1/auth/login', {
                method: 'POST',
                body: JSON.stringify({
                    email: $('loginEmail').value.trim(),
                    password: $('loginPassword').value
                })
            });

            if (!result?.token) {
                throw new Error('Login response did not include a token.');
            }

            state.token = result.token;
            sessionStorage.setItem('lifeos_token', state.token);

            await loadMe();

            if (state.token) {
                await loadDocuments();
            }
        } catch (error) {
            showMessage('authMessage', error.message);
        } finally {
            setBusy(form, false);
        }
    });

    // CREATE ACCOUNT
    $('registerForm').addEventListener('submit', async (event) => {
        event.preventDefault();

        const form = event.currentTarget;
        clearMessage('authMessage');
        setBusy(form, true);

        try {
            const result = await api('/api/v1/auth/register', {
                method: 'POST',
                body: JSON.stringify({
                    name: $('registerName').value.trim(),
                    email: $('registerEmail').value.trim(),
                    password: $('registerPassword').value
                })
            });

            const registeredEmail = $('registerEmail').value.trim();

            showAuth('login');
            $('loginEmail').value = registeredEmail;

            showMessage(
                'authMessage',
                result?.message || 'Account created. Sign in to continue.',
                'success'
            );
        } catch (error) {
            showMessage('authMessage', error.message);
        } finally {
            setBusy(form, false);
        }
    });

    // PDF FILE SELECTION
    $('pdfFile').addEventListener('change', () => {
        const file = $('pdfFile').files[0];

        $('fileLabel').textContent = file
            ? file.name
            : 'Choose a PDF to upload';

        clearMessage('uploadMessage');
    });

    const dropZone = $('dropZone');

    ['dragenter', 'dragover'].forEach((name) => {
        dropZone.addEventListener(name, (event) => {
            event.preventDefault();
            dropZone.classList.add('dragover');
        });
    });

    ['dragleave', 'drop'].forEach((name) => {
        dropZone.addEventListener(name, (event) => {
            event.preventDefault();
            dropZone.classList.remove('dragover');
        });
    });

    dropZone.addEventListener('drop', (event) => {
        const file = event.dataTransfer.files[0];

        if (file) {
            const transfer = new DataTransfer();
            transfer.items.add(file);

            $('pdfFile').files = transfer.files;
            $('fileLabel').textContent = file.name;
        }
    });

    // PDF UPLOAD
    $('uploadForm').addEventListener('submit', async (event) => {
        event.preventDefault();

        const form = event.currentTarget;
        clearMessage('uploadMessage');

        const file = $('pdfFile').files[0];

        if (!file) {
            showMessage('uploadMessage', 'Choose a PDF first.');
            return;
        }

        if (
            !(file.type === 'application/pdf' ||
                file.name.toLowerCase().endsWith('.pdf'))
        ) {
            showMessage('uploadMessage', 'Please choose a PDF file.');
            return;
        }

        if (file.size > 10 * 1024 * 1024) {
            showMessage('uploadMessage', 'The PDF must be 10 MB or smaller.');
            return;
        }

        setBusy(form, true);

        try {
            const body = new FormData();
            body.append('file', file);

            const doc = await api('/api/v1/documents', {
                method: 'POST',
                body
            });

            state.documents.unshift(doc);
            state.selectedId = doc.documentId;

            renderDocuments();

            $('pdfFile').value = '';
            $('fileLabel').textContent = 'Choose a PDF to upload';

            showMessage(
                'uploadMessage',
                'PDF uploaded successfully. Next, extract its text.',
                'success'
            );

            clearMessage('documentMessage');
        } catch (error) {
            showMessage('uploadMessage', error.message);
        } finally {
            setBusy(form, false);
        }
    });

    function selectedDocument() {
        return state.documents.find(
            (doc) => doc.documentId === state.selectedId
        );
    }

    // EXTRACT TEXT
    $('extractBtn').addEventListener('click', async () => {
        const doc = selectedDocument();
        if (!doc) return;

        const button = $('extractBtn');
        const idleHtml =
            '<i class="bi bi-file-earmark-text me-2"></i>Extract text';

        clearMessage('documentMessage');

        setButtonBusy(
            button,
            true,
            idleHtml,
            '<span class="spinner-border spinner-border-sm me-2"></span>Extracting…'
        );

        try {
            const message = await api(
                `/api/v1/documents/${encodeURIComponent(doc.documentId)}/extract`,
                { method: 'POST' }
            );

            showMessage(
                'documentMessage',
                typeof message === 'string'
                    ? message
                    : 'Text extraction completed.',
                'success'
            );

            await loadDocumentText(false);
        } catch (error) {
            showMessage('documentMessage', error.message);
        } finally {
            setButtonBusy(button, false, idleHtml);
        }
    });

    async function loadDocumentText(showPanel = true) {
        const doc = selectedDocument();
        if (!doc) return;

        try {
            const pages = await api(
                `/api/v1/documents/${encodeURIComponent(doc.documentId)}/text`
            );

            $('pageContents').innerHTML = (pages || []).map((page) => `
        <article class="page-card">
          <h4>PAGE ${escapeHtml(page.pageNumber)}</h4>
          <p>${escapeHtml(page.content || '')}</p>
        </article>
      `).join('') ||
                '<p class="text-secondary small mb-0">No extracted text found. Try Extract text first.</p>';

            if (showPanel) {
                $('textPanel').classList.remove('d-none');
            } else {
                showMessage(
                    'documentMessage',
                    `Extracted ${(pages || []).length} page(s).`,
                    'success'
                );
            }

            return pages;
        } catch (error) {
            showMessage('documentMessage', error.message);
        }
    }

    $('viewTextBtn').addEventListener('click', async () => {
        $('textPanel').classList.toggle('d-none');

        if (!$('textPanel').classList.contains('d-none')) {
            await loadDocumentText(true);
        }
    });

    // GENERATE SUMMARY
    $('summaryBtn').addEventListener('click', async () => {
        const doc = selectedDocument();
        if (!doc) return;

        const button = $('summaryBtn');
        const idleHtml = '<i class="bi bi-stars me-2"></i>Generate summary';

        clearMessage('documentMessage');

        setButtonBusy(
            button,
            true,
            idleHtml,
            '<span class="spinner-border spinner-border-sm me-2"></span>Generating…'
        );

        try {
            const result = await api(
                `/api/v1/documents/${encodeURIComponent(doc.documentId)}/summarize`,
                { method: 'POST' }
            );

            $('summaryText').textContent =
                result.summary || 'No summary returned.';

            $('keyPoints').innerHTML = (result.keyPoints || [])
                .map((point) => `<li>${escapeHtml(point)}</li>`)
                .join('') || '<li>No key points returned.</li>';

            $('summaryPanel').classList.remove('d-none');
        } catch (error) {
            showMessage(
                'documentMessage',
                `Summary failed: ${error.message}. Check that your AI provider is running and has enough memory.`,
                'danger'
            );
        } finally {
            setButtonBusy(button, false, idleHtml);
        }
    });

    // ASK A QUESTION
    $('questionForm').addEventListener('submit', async (event) => {
        event.preventDefault();

        const form = event.currentTarget;
        const doc = selectedDocument();

        if (!doc) return;

        const question = $('questionInput').value.trim();
        if (!question) return;

        const button = form.querySelector('button[type="submit"]');
        const idleHtml = '<i class="bi bi-send me-1"></i>Ask';

        clearMessage('questionMessage');
        $('answerBox').classList.add('d-none');

        setButtonBusy(
            button,
            true,
            idleHtml,
            '<span class="spinner-border spinner-border-sm"></span>'
        );

        try {
            const result = await api(
                `/api/v1/documents/${encodeURIComponent(doc.documentId)}/ask`,
                {
                    method: 'POST',
                    body: JSON.stringify({ question })
                }
            );

            $('answerText').textContent =
                result.answer || 'No answer returned.';

            $('answerSource').textContent =
                result.source || 'Source page not identified';

            $('answerBox').classList.remove('d-none');
        } catch (error) {
            showMessage(
                'questionMessage',
                `Question failed: ${error.message}. Make sure text has been extracted and your AI provider is available.`,
                'danger'
            );
        } finally {
            setButtonBusy(button, false, idleHtml);
        }
    });

    // INITIALIZE APP
    if (state.token) {
        loadMe().then(() => {
            if (state.token) loadDocuments();
        });
    } else {
        showAuth();
    }

    // ==============================
    // ADMIN DASHBOARD
    // ==============================

    const adminState = {
        page: 0,
        size: 10,
        totalPages: 0,
        totalElements: 0
    };

    function hasAdminRole(user) {
        const roles = [
            ...(Array.isArray(user?.roles) ? user.roles : []),
            ...(user?.role ? [user.role] : [])
        ];

        return roles.some(role => {
            const name = typeof role === 'string'
                ? role
                : role?.authority || role?.name;

            return String(name || '').replace(/^ROLE_/, '') === 'ADMIN';
        });
    }

    function updateAdminAccess() {
        const isAdmin = hasAdminRole(state.user);

        $('adminNavBtn').classList.toggle('d-none', !isAdmin);

        // If the current user is not an admin, close the admin view.
        if (!isAdmin) {
            $('adminView').classList.add('d-none');
            $('workspaceView').classList.remove('d-none');
        }
    }

    function showWorkspace() {
        $('adminView').classList.add('d-none');
        $('workspaceView').classList.remove('d-none');
    }

    async function showAdminDashboard() {
        if (!hasAdminRole(state.user)) {
            showMessage(
                'authMessage',
                'You do not have permission to access the admin dashboard.'
            );
            return;
        }

        $('workspaceView').classList.add('d-none');
        $('adminView').classList.remove('d-none');

        adminState.page = 0;
        await loadAdminDocuments();
    }

    async function loadAdminDocuments() {
        const table = $('adminDocumentTable');

        table.innerHTML = `
      <tr>
        <td colspan="6" class="text-center py-4">
          <span class="spinner-border spinner-border-sm me-2"></span>
          Loading documents...
        </td>
      </tr>
    `;

        clearMessage('adminMessage');

        try {
            const result = await api(
                `/api/v1/admin/documents?page=${adminState.page}&size=${adminState.size}`
            );

            // Spring Data Page response uses "content".
            const docs = Array.isArray(result)
                ? result
                : (result?.content || []);

            adminState.totalElements =
                result?.totalElements ?? docs.length;

            adminState.totalPages =
                result?.totalPages ?? (docs.length ? 1 : 0);

            $('adminTotalDocs').textContent =
                adminState.totalElements;

            $('adminCurrentPage').textContent =
                adminState.page + 1;

            $('adminPageInfo').textContent =
                adminState.totalPages > 0
                    ? `Page ${adminState.page + 1} of ${adminState.totalPages}`
                    : 'No pages';

            $('adminPrevBtn').disabled =
                adminState.page <= 0;

            $('adminNextBtn').disabled =
                adminState.page + 1 >= adminState.totalPages;

            if (docs.length === 0) {
                table.innerHTML = `
          <tr>
            <td colspan="6" class="text-center text-secondary py-4">
              No documents found.
            </td>
          </tr>
        `;
                return;
            }

            table.innerHTML = docs.map(doc => {
                // The DTO previously proposed uses "id" and "uploadedAt".
                // Support "documentId" and "createdAt" if your API uses those instead.
                const id = doc.id ?? doc.documentId;
                const uploaded = doc.uploadedAt ?? doc.createdAt;

                return `
          <tr>
            <td>
              <div class="fw-semibold">
                <i class="bi bi-file-earmark-pdf text-danger me-2"></i>
                ${escapeHtml(doc.fileName || 'Untitled PDF')}
              </div>
              <div class="small text-secondary">
                ${escapeHtml(String(id || ''))}
              </div>
            </td>

            <td>${escapeHtml(doc.userId || '—')}</td>
            <td>${escapeHtml(formatSize(Number(doc.fileSize || 0)))}</td>
            <td>
              <span class="badge text-bg-light">
                ${escapeHtml(doc.status || 'UNKNOWN')}
              </span>
            </td>
            <td>${escapeHtml(
                    uploaded ? new Date(uploaded).toLocaleString() : '—'
                )}</td>
            <td>
              <button type="button"
                class="btn btn-outline-danger btn-sm"
                data-delete-id="${escapeHtml(id || '')}"
                ${id ? '' : 'disabled'}>
                <i class="bi bi-trash me-1"></i>Delete
              </button>
            </td>
          </tr>
        `;
            }).join('');

        } catch (error) {
            table.innerHTML = `
        <tr>
          <td colspan="6" class="text-center text-danger py-4">
            Could not load documents.
          </td>
        </tr>
      `;

            showMessage(
                'adminMessage',
                `Admin API error: ${error.message}`
            );
        }
    }

    $('adminNavBtn').addEventListener('click', showAdminDashboard);
    $('backToWorkspaceBtn').addEventListener('click', showWorkspace);
    $('refreshAdminDocsBtn').addEventListener('click', loadAdminDocuments);

    $('adminPrevBtn').addEventListener('click', async () => {
        if (adminState.page > 0) {
            adminState.page--;
            await loadAdminDocuments();
        }
    });

    $('adminNextBtn').addEventListener('click', async () => {
        if (adminState.page + 1 < adminState.totalPages) {
            adminState.page++;
            await loadAdminDocuments();
        }
    });

    $('adminDocumentTable').addEventListener('click', async event => {
        const button = event.target.closest('[data-delete-id]');
        if (!button) return;

        const id = button.dataset.deleteId;
        if (!id) return;

        if (!confirm(
            'Are you sure you want to delete this document? This action cannot be undone.'
        )) {
            return;
        }

        button.disabled = true;

        try {
            await api(
                `/api/v1/admin/documents/${encodeURIComponent(id)}`,
                { method: 'DELETE' }
            );

            showMessage(
                'adminMessage',
                'Document deleted successfully.',
                'success'
            );

            await loadAdminDocuments();

        } catch (error) {
            showMessage(
                'adminMessage',
                `Delete failed: ${error.message}`
            );

            button.disabled = false;
        }
    });
})();