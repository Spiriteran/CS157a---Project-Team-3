    function queryParam(name) {
        return new URLSearchParams(window.location.search).get(name);
    }

    // AvailabilityPageServlet renders the space list; ?space_id= preselects one and loads its slots.
    function populateSpaces() {
        window.spaceRows = Array.from(document.getElementById('space').options)
            .map(o => ({ space_id: o.value, reservable: o.dataset.reservable === 'true', fee: Number(o.dataset.fee), label: o.dataset.label }));
        if (queryParam('space_id')) loadAvailability();
    }

    // FR-3: time-slot availability for the chosen space.
    async function loadAvailability() {
        const spaceId = document.getElementById('space').value;
        const host = document.getElementById('schedule');
        host.innerHTML = '<p class="result-meta">Loading...</p>';
        const data = await fetchFr(3, { space_id: spaceId });
        // Only reservation users and admins get booking controls; walk-in spaces cannot be reserved.
        const me = await Auth.getMe();
        const role = me && me.roleName;
        const space = (window.spaceRows || []).find(s => String(s.space_id) === String(spaceId));
        const openPlay = space && !space.reservable;
        const canBook = !openPlay && (role === 'RESERVATION_USER' || role === 'ADMIN' || !me);

        if (data.error) { host.innerHTML = '<div class="card card-pad"><p class="err-state">' + esc(data.error) + '</p></div>'; return; }

        let inner = '<p class="result-meta">Upcoming time slots for space #' + esc(spaceId) + '</p>';
        if (space) inner += '<p class="form-note" data-testid="access-summary">' + esc(space.label) +
            (space.reservable && space.fee > 0 ? '. Reserving needs a billing address and payment method; nothing is charged.' : '') + '</p>';
        if (openPlay) inner += '<p class="form-note" data-testid="open-play-note">This is a walk-in space: drop in when it is open. It cannot be reserved.</p>';
        else if (me && !canBook) inner += '<p class="form-note" data-testid="upgrade-note">Reserving needs a reservation account. <a href="profile.html#upgrade">Upgrade in your profile</a>.</p>';
        if (!data.rows || data.rows.length === 0) {
            inner += '<p class="empty-state">No time slots scheduled for this space.</p>';
        } else {
            data.rows.forEach(r => {
                const isPast = !(new Date(String(r.start_time).replace(' ', 'T')) > new Date());
                if (isPast) return; // past slots are never offered
                const label = r.availability;
                const canReserve = canBook && String(r.availability).toUpperCase() === 'AVAILABLE';
                inner += `
                    <div class="slot-row" data-testid="avail-slot" data-slot-id="${esc(r.slot_id)}">
                        <span class="slot-time">${formatDateTime(r.start_time)}
                            <small>until ${formatDateTime(r.end_time)}</small></span>
                        <span class="badge ${isPast ? 'slate' : statusClass(r.availability)}">${esc(label)}</span>
                        ${canReserve ? `<button class="btn btn-primary btn-sm" type="button" data-testid="reserve-${esc(r.slot_id)}" data-reserve="${esc(r.slot_id)}">Reserve</button>` : ''}
                    </div>`;
            });
        }
        host.innerHTML = '<div class="card card-pad">' + inner + '</div>';
    }

    async function postReservation(url, slotId) {
        const res = await fetch(url, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ slot_id: Number(slotId), space_id: Number(document.getElementById('space').value) })
        });
        const data = await res.json();
        if (res.status === 401) {
            alert('Please sign in first to reserve a space.');
            const here = 'availability.html?space_id=' + document.getElementById('space').value;
            window.location.href = 'login.html?next=' + encodeURIComponent(here);
        } else if (res.status === 403) {
            // Not eligible yet: collect billing/payment/2FA, then retry this slot.
            pendingSlotId = slotId;
            showEligibility(data.error || 'Your account is not eligible to reserve yet.');
        } else if (!res.ok) {
            heldSlotId = null;
            alert(data.error || 'Could not complete reservation.');
            loadAvailability();
        }
        return res.ok ? data : null;
    }

    let heldSlotId = null;   // a hold already taken: a retry confirms it, since re-holding one's own slot is refused

    async function reserveSlot(slotId) {
        if (String(heldSlotId) !== String(slotId)) {
            if (!await postReservation('api/reservations/lock', slotId)) return;
            heldSlotId = slotId;
        }
        const data = await postReservation('api/reservations', slotId);
        if (!data) return;
        heldSlotId = null;
        document.getElementById('eligibility').style.display = 'none';
        alert('Reservation confirmed! (#' + data.reservation_id + ')');
        loadAvailability();
    }

    function showEligibility(message) {
        const panel = document.getElementById('eligibility');
        panel.style.display = 'block';
        // Billing fields appear only when the refusal is about payment (a reservation with a fee).
        document.getElementById('elig-pay').style.display = /payment/i.test(message) ? '' : 'none';
        panel.scrollIntoView({ behavior: 'smooth' });
        setEligMsg(message);
    }

    document.getElementById('schedule').addEventListener('click', event => {
        const target = event.target.closest('button[data-reserve]');
        if (target) reserveSlot(target.dataset.reserve);
    });

    let pendingSlotId = null;

    function setEligMsg(msg) {
        const el = document.getElementById('elig-msg');
        el.textContent = msg;
        el.style.display = msg ? 'block' : 'none';
    }

    // POST /api/reservations/eligibility stores billing, payment and 2FA on the USER row, then retries the reservation.
    async function saveEligibility() {
        const billing = document.getElementById('elig-billing').value.trim();
        const payment = document.getElementById('elig-payment').value.trim();
        if (!billing || !payment) {
            setEligMsg('Billing address and payment method are required.');
            return;
        }
        const res = await fetch('api/reservations/eligibility', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                billing_address: billing,
                payment_method_stub: payment,
            })
        });
        const data = await res.json();
        if (!res.ok) {
            setEligMsg(data.error || 'Could not save reservation details.');
            return;
        }
        setEligMsg('');
        if (pendingSlotId === null) document.getElementById('eligibility').style.display = 'none';
        if (pendingSlotId !== null) {
            await reserveSlot(pendingSlotId);
        }
    }

    window.addEventListener('DOMContentLoaded', () => {
        populateSpaces();
        if (queryParam('setup') === '1') showEligibility('Add your billing and payment details to reserve.');
    });
