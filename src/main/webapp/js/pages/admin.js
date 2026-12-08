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
        const meta = [u.role_name, u.email_verified ? 'email verified' : 'email unverified', u.twofa_enabled ? '2FA on' : '2FA off'].join(' · ');
        const r = row(u.email, meta, el('div', { className: 'reservation-actions' }, select, save));
        r.dataset.testid = 'admin-user';
        return r;
    }));
}
function createSpace(event) { event.preventDefault(); adminPost('create_space', formValues(event.target)); event.target.reset(); }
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
        ...section('Spaces', data.spaces.map(s => row(s.space_name, [s.facility_name, s.space_type, s.access_mode, '$' + s.price, s.is_active].join(' · '), button('Deactivate', 'deactivate', { id: s.space_id })))),
        ...section('Availability', data.slots.map(s => row(s.space_name, plainDate(s.start_time) + ' · ' + s.status, button('Change status', 'slot', { id: s.slot_id })))),
        ...section('Reservations', data.reservations.map(r => row(r.email, [r.space_name, plainDate(r.start_time), r.status].join(' · '), r.status === 'CONFIRMED' ? reservationControls(r, data.spaces) : null))),
        ...section('Events', data.events.map(e => { const del = button('Delete event', 'deleteEvent', { id: e.event_id, title: e.title }); del.setAttribute('data-testid', 'admin-delete-event-' + e.event_id); return row(e.title, e.visibility + ' · ' + e.description, el('span', {}, button('Edit', 'event', { id: e.event_id, title: e.title, description: e.description, visibility: e.visibility }), del)); })),
        ...section('Comments', data.comments.map(c => row(c.email + ' · ' + c.title, c.body, button('Delete', 'comment', { id: c.comment_id }))))
    );
}
// FR-30: move another user's reservation. The slot list is the same one the booking page offers (B-04).
function reservationControls(r, spaces) {
    const move = el('button', { type: 'button', className: 'btn btn-ghost', textContent: 'Move' });
    move.dataset.testid = 'admin-move-' + r.reservation_id;
    const box = el('span', { className: 'reservation-actions' }, move, button('Cancel', 'cancel', { id: r.reservation_id }));
    move.addEventListener('click', () => {
        const space = el('select', { 'aria-label': 'New space' }, el('option', { value: '', textContent: 'Choose space' }),
            ...spaces.filter(s => s.access_mode !== 'OPEN_PLAY' && String(s.is_active) !== 'false' && String(s.is_active) !== '0')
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
