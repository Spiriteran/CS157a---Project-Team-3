// All database values go into the page through textContent and dataset, never into markup or inline handlers.
function el(tag, props = {}, ...children) {
    const node = Object.assign(document.createElement(tag), props);
    node.append(...children);
    return node;
}
async function adminPost(action, values) {
    const response = await fetch('api/admin-console', { method: 'POST', headers: { 'Content-Type': 'application/json' }, credentials: 'same-origin', body: JSON.stringify({ action, ...values }) });
    const data = await response.json();
    alert(data.message || data.error);
    if (data.ok) loadAdmin();
}
function formValues(form) { return Object.fromEntries(new FormData(form).entries()); }
// /api/admin/* endpoints take snake_case JSON and answer {ok} or {error}.
async function adminApi(path, body) {
    const response = await fetch('api/admin/' + path, { method: 'POST', headers: { 'Content-Type': 'application/json' }, credentials: 'same-origin', body: JSON.stringify(body) });
    const data = await response.json().catch(() => ({}));
    alert(response.ok ? 'Saved.' : (data.error || 'Request failed.'));
    return response.ok;
}
function numberOrNull(v) { return v === '' || v === undefined ? null : Number(v); }
async function createFacility(event) {
    event.preventDefault();
    const v = formValues(event.target);
    const lat = numberOrNull(v.latitude), lng = numberOrNull(v.longitude);
    if ((lat !== null && !(lat >= -90 && lat <= 90)) || (lng !== null && !(lng >= -180 && lng <= 180))) { alert('Latitude must be -90..90 and longitude -180..180.'); return; }
    if (await adminApi('facilities', { city_id: Number(v.city_id), name: v.name.trim(), address: v.address.trim(), latitude: lat, longitude: lng })) { event.target.reset(); loadAdmin(); }
}
async function createSlot(event) {
    event.preventDefault();
    const v = formValues(event.target);
    if (await adminApi('slots', { space_id: Number(v.space_id), start_time: v.start_time, end_time: v.end_time, status: v.status })) { event.target.reset(); loadAdmin(); }
}
const ROLES = [[1, 'GENERAL_USER'], [2, 'RESERVATION_USER'], [3, 'ADMIN']];
async function loadUsers() {
    const host = document.getElementById('users');
    const response = await fetch('api/admin/users', { credentials: 'same-origin' });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) { host.replaceChildren(el('p', { className: 'err-state', textContent: data.error || 'Administrator access is required.' })); return; }
    host.replaceChildren(...data.rows.map(u => {
        const select = el('select', { 'aria-label': 'Role for ' + u.email });
        select.dataset.testid = 'role-select-' + u.user_id;
        ROLES.forEach(([id, name]) => select.append(el('option', { value: String(id), textContent: name, selected: name === u.role_name })));
        const save = el('button', { type: 'button', className: 'btn btn-ghost', textContent: 'Save role' });
        save.dataset.testid = 'role-save-' + u.user_id;
        save.addEventListener('click', async () => { if (await adminApi('users/role', { user_id: u.user_id, role_id: Number(select.value) })) loadUsers(); });
        const meta = [u.is_active ? 'active' : 'deactivated', u.role_name, u.email_verified ? 'email verified' : 'email unverified', u.twofa_enabled ? '2FA on' : '2FA off'].join(' · ');
        // D-19: activation is separate from the role, and nothing is deleted. Passwords are never shown or set here.
        const toggle = el('button', { type: 'button', className: 'btn btn-ghost', textContent: u.is_active ? 'Deactivate' : 'Reactivate' });
        toggle.dataset.testid = 'user-active-' + u.user_id;
        toggle.addEventListener('click', async () => { if (await adminApi('users/active', { user_id: u.user_id, active: !u.is_active })) loadUsers(); });
        const edit = (label, testid, path, key, current) => {
            const b = el('button', { type: 'button', className: 'btn btn-ghost', textContent: label });
            b.dataset.testid = testid + u.user_id;
            b.addEventListener('click', async () => {
                const value = prompt(label + ' for ' + u.email + ':', current || '');
                if (value !== null && await adminApi(path, { user_id: u.user_id, [key]: value.trim() })) loadUsers();
            });
            return b;
        };
        const r = row(u.email, meta, el('div', { className: 'reservation-actions' }, select, save, toggle,
            edit('Change email', 'user-email-', 'users/email', 'email', u.email),
            edit('Change phone', 'user-phone-', 'users/phone', 'phone', u.phone_num)));
        r.dataset.testid = 'admin-user';
        return r;
    }));
}
function createSpace(event) { event.preventDefault(); adminPost('create_space', formValues(event.target)); event.target.reset(); }
function isOn(v) { return String(v) === 'true' || String(v) === '1'; }
// Space row controls: edit every column in place, or deactivate.
function spaceControls(s) {
    const edit = el('button', { type: 'button', className: 'btn btn-ghost', textContent: 'Edit' });
    edit.dataset.testid = 'space-edit-' + s.space_id;
    const box = el('span', { className: 'reservation-actions' }, edit, button('Deactivate', 'deactivate', { id: s.space_id }));
    edit.addEventListener('click', () => {
        const field = (label, props, testid) => {
            const input = el('input', props);
            input.dataset.testid = testid;
            return [input, el('label', {}, label + ' ', input)];
        };
        const [name, nameL] = field('Name', { value: s.space_name }, 'edit-space-name');
        const [type, typeL] = field('Type', { value: s.space_type }, 'edit-space-type');
        const [access, accessL] = field('Access fee', { type: 'number', min: '0', step: '0.01', value: s.access_fee }, 'edit-space-access-fee');
        const [reservable, reservableL] = field('Reservable', { type: 'checkbox', checked: isOn(s.is_reservable) }, 'edit-space-reservable');
        const [fee, feeL] = field('Reservation fee', { type: 'number', min: '0', step: '0.01', value: s.reservation_fee }, 'edit-space-reservation-fee');
        const [description, descriptionL] = field('Description', { value: s.description || '', maxLength: 500 }, 'edit-space-description');
        const save = el('button', { type: 'button', className: 'btn btn-primary', textContent: 'Save space' });
        save.dataset.testid = 'edit-space-save';
        save.addEventListener('click', () => adminPost('update_space', { spaceId: String(s.space_id), name: name.value, spaceType: type.value,
            accessFee: access.value, reservable: String(reservable.checked), reservationFee: fee.value, description: description.value }));
        box.replaceChildren(nameL, typeL, accessL, reservableL, feeL, descriptionL, save);
    });
    return box;
}
function button(label, action, data) {
    const node = el('button', { type: 'button', className: 'btn btn-ghost', textContent: label });
    Object.assign(node.dataset, data, { action });
    return node;
}
function row(title, meta, control) {
    const text = el('div', {}, el('strong', { textContent: title }), el('div', { className: 'meta', textContent: meta }));
    return el('div', { className: 'reservation-row' }, text, ...(control ? [control] : []));
}
function plainDate(raw) {
    const date = new Date(String(raw).replace(' ', 'T'));
    return isNaN(date) ? String(raw) : date.toLocaleString('en-US', { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' });
}
async function loadAdmin() {
    const response = await fetch('api/admin-console', { credentials: 'same-origin' });
    const data = await response.json();
    const host = document.getElementById('admin');
    if (response.status === 403 || data.error) {
        host.replaceChildren(el('p', { className: 'err-state', textContent: response.status === 403 ? 'Administrator access is required.' : data.error }));
        return;
    }
    const section = (heading, rows) => [el('h2', { textContent: heading }), el('div', { className: 'admin-list' }, ...rows)];
    host.replaceChildren(
        ...section('Spaces', data.spaces.map(s => row(s.space_name, [s.facility_name, s.space_type, s.access_label, isOn(s.is_active) ? 'active' : 'inactive'].join(' · '), spaceControls(s)))),
        ...section('Availability', data.slots.map(s => row(s.space_name, plainDate(s.start_time) + ' · ' + s.status, button('Change status', 'slot', { id: s.slot_id })))),
        ...section('Reservations', data.reservations.map(r => row(r.email, [r.space_name, plainDate(r.start_time), r.status].join(' · '), r.status === 'CONFIRMED' ? reservationControls(r, data.spaces) : null))),
        ...section('Events', data.events.map(e => { const del = button('Delete event', 'deleteEvent', { id: e.event_id, title: e.title }); del.setAttribute('data-testid', 'admin-delete-event-' + e.event_id); return row(e.title, e.visibility + ' · ' + e.description, el('span', {}, button('Edit', 'event', { id: e.event_id, title: e.title, description: e.description, visibility: e.visibility }), del)); })),
        ...section('Comments', data.comments.map(c => { const fix = button('Edit', 'editComment', { id: c.comment_id, body: c.body }); fix.setAttribute('data-testid', 'admin-edit-comment-' + c.comment_id); return row(c.email + ' · ' + c.title, c.body, el('span', {}, fix, button('Delete', 'comment', { id: c.comment_id }))); }))
    );
}
// FR-30: move another user's reservation. The slot list is the same one the booking page offers (B-04).
function reservationControls(r, spaces) {
    const move = el('button', { type: 'button', className: 'btn btn-ghost', textContent: 'Move' });
    move.dataset.testid = 'admin-move-' + r.reservation_id;
    const box = el('span', { className: 'reservation-actions' }, move, button('Cancel', 'cancel', { id: r.reservation_id }));
    move.addEventListener('click', () => {
        const space = el('select', { 'aria-label': 'New space' }, el('option', { value: '', textContent: 'Choose space' }),
            ...spaces.filter(s => isOn(s.is_reservable) && isOn(s.is_active))
                .map(s => el('option', { value: String(s.space_id), textContent: s.space_name + ' · ' + s.facility_name })));
        const slot = el('select', { 'aria-label': 'New time' }, el('option', { value: '', textContent: 'Choose time' }));
        const save = el('button', { type: 'button', className: 'btn btn-primary', textContent: 'Save move' });
        space.dataset.testid = 'admin-move-space'; slot.dataset.testid = 'admin-move-slot'; save.dataset.testid = 'admin-move-save';
        space.addEventListener('change', async () => {
            const response = await fetch('api/booking?space_id=' + encodeURIComponent(space.value), { credentials: 'same-origin' });
            const data = await response.json().catch(() => ({}));
            slot.replaceChildren(el('option', { value: '', textContent: (data.slots || []).length ? 'Choose time' : 'No open times' }),
                ...(data.slots || []).map(s => el('option', { value: String(s.slot_id), textContent: plainDate(s.start_time) })));
        });
        save.addEventListener('click', () => {
            if (!space.value || !slot.value) { alert('Choose a space and a time.'); return; }
            adminPost('move_reservation', { reservationId: String(r.reservation_id), spaceId: space.value, slotId: slot.value });
        });
        box.replaceChildren(space, slot, save);
    });
    return box;
}
const ACTIONS = {
    deactivate: d => adminPost('deactivate_space', { spaceId: d.id }),
    cancel: d => adminPost('cancel_reservation', { reservationId: d.id }),
    comment: d => adminPost('delete_comment', { commentId: d.id }),
    editComment: d => { const body = prompt('Comment text:', d.body); if (body !== null) adminPost('update_comment', { commentId: d.id, body }); },
    deleteEvent: d => { if (confirm('Delete event "' + d.title + '" with its comments, RSVPs and images? The reservation stays confirmed.')) adminPost('delete_event', { eventId: d.id }); },
    slot: d => { const status = prompt('Enter AVAILABLE, OPEN_PLAY, or CLOSED:'); if (status) adminPost('update_slot', { slotId: d.id, status }); },
    event: d => {
        const title = prompt('Event title:', d.title); if (title === null) return;
        const description = prompt('Description:', d.description); if (description === null) return;
        const visibility = prompt('PUBLIC or PRIVATE:', d.visibility); if (visibility === null) return;
        adminPost('update_event', { eventId: d.id, title, description, visibility });
    }
};
document.getElementById('admin').addEventListener('click', event => {
    const target = event.target.closest('button[data-action]');
    if (target) ACTIONS[target.dataset.action](target.dataset);
});
window.addEventListener('DOMContentLoaded', () => { loadAdmin(); loadUsers(); });
