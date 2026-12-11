    // "All locations" (c1f4a17, Rishil Patel) is the default; the ten seeded Santa Clara County
    // cities follow. A city without spaces shows a clear message instead of failing.
    const CITY_MAPS = {
        'all': { name: 'All locations', center: [37.39, -121.95], zoom: 10, all: true },
        'san-jose': { name: 'San Jose', center: [37.3382, -121.8863], zoom: 12 },
        'santa-clara': { name: 'Santa Clara', center: [37.3541, -121.9552], zoom: 13 },
        'sunnyvale': { name: 'Sunnyvale', center: [37.3688, -122.0363], zoom: 13 },
        'mountain-view': { name: 'Mountain View', center: [37.3861, -122.0839], zoom: 13 },
        'palo-alto': { name: 'Palo Alto', center: [37.4419, -122.1430], zoom: 13 },
        'cupertino': { name: 'Cupertino', center: [37.3230, -122.0322], zoom: 13 },
        'milpitas': { name: 'Milpitas', center: [37.4323, -121.8996], zoom: 13 },
        'fremont': { name: 'Fremont', center: [37.5483, -121.9886], zoom: 12 },
        'los-gatos': { name: 'Los Gatos', center: [37.2358, -121.9624], zoom: 13 },
        'campbell': { name: 'Campbell', center: [37.2872, -121.9500], zoom: 13 }
    };
    const markersByFacility = {};
    const facilityIdsByName = {};
    let publicEvents = [];
    let availability = null;          // space_id -> {reservable, open_slots, next_open} from the search route
    let cityMap = null;
    let facilityMarkers = null;
    let currentCity = 'all';
    let lastPoints = [];
    let mapTilesLoaded = false;
    let mapTileErrors = 0;

    function initMap() {
        const status = document.getElementById('map-status');
        if (!window.L) {
            status.textContent = 'Using the built-in facility map.';
            return;
        }

        const city = CITY_MAPS[currentCity];
        cityMap = L.map('city-map').setView(city.center, city.zoom);
        const tiles = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        }).addTo(cityMap);
        tiles.on('tileload', () => { mapTilesLoaded = true; });
        tiles.on('tileerror', () => {
            mapTileErrors += 1;
            if (!mapTilesLoaded && mapTileErrors >= 2 && cityMap) {
                cityMap.remove();
                cityMap = null;
                facilityMarkers = null;
                renderStaticMap(currentCity, []);
                loadMap(currentCity);
            }
        });
        facilityMarkers = L.layerGroup().addTo(cityMap);
    }

    function showCityMap(cityKey) {
        currentCity = CITY_MAPS[cityKey] ? cityKey : 'all';
        document.getElementById('map-city').value = currentCity;
        loadMap(currentCity);
    }

    /** Bookable-slot counts per space, from the same rules the booking page uses (one request). */
    async function loadAvailability() {
        if (availability) return availability;
        availability = {};
        try {
            const res = await fetch('api/spaces/search');
            const data = await res.json();
            (data.rows || []).forEach(r => { availability[String(r.space_id)] = r; });
        } catch (e) { /* popups then say availability is unknown */ }
        return availability;
    }

    // D-18: the Access fee and Reservation filters apply to the map as well as to the search table.
    function matchesFees(row) {
        const space = (availability || {})[String(row.space_id)];
        const access = document.getElementById('access').value;
        const booking = document.getElementById('booking').value;
        if (!space || (!access && !booking)) return true;
        if (access && access !== (Number(space.access_fee) > 0 ? 'paid' : 'free')) return false;
        const kind = !space.reservable ? 'none' : (Number(space.reservation_fee) > 0 ? 'paid' : 'free');
        return !booking || booking === kind;
    }
    ['access', 'booking'].forEach(id => document.getElementById(id).addEventListener('change', () => { showCityMap(currentCity); runSearch(); }));

    function groupByFacility(rows) {
        const facilities = new Map();
        rows.forEach(row => {
            const key = String(row.facility_id);
            if (!facilities.has(key)) facilities.set(key, { row, spaces: [] });
            facilityIdsByName[row.facility_name] = row.facility_id;
            facilities.get(key).spaces.push(row);
        });
        return facilities;
    }

    function statusText(city, rows, facilities) {
        if (facilities.size === 0) {
            return 'No mapped spaces in ' + city.name + ' yet. Demo data is focused on San Jose.';
        }
        return rows.length + ' space' + (rows.length === 1 ? '' : 's') + ' across ' + facilities.size +
            ' facilit' + (facilities.size === 1 ? 'y' : 'ies') + ' in ' + city.name;
    }

    function markerHtml(row, count) {
        return '<span class="facility-marker" data-testid="map-pin" data-facility="' + esc(row.facility_id) +
            '" aria-label="' + esc(row.facility_name) + ', ' + count + ' space' + (count === 1 ? '' : 's') + '">' +
            '<b>' + count + '</b></span>';
    }

    async function loadMap(cityKey) {
        const city = CITY_MAPS[cityKey];
        const status = document.getElementById('map-status');
        status.textContent = 'Loading ' + city.name + ' spaces...';

        const [data] = await Promise.all([
            fetchFr(6, { city: city.all ? 'all' : city.name }),
            loadAvailability(),
            publicEvents.length ? null : fetchFr(4).then(ev => { publicEvents = ev.rows || []; })
        ]);
        if (cityKey !== currentCity) return;          // a newer choice superseded this one
        if (data.error) {
            status.textContent = data.error;
            return;
        }
        const rows = (data.rows || []).filter(matchesFees);
        renderSpaceDirectory(rows, city);

        if (!cityMap || !facilityMarkers) {
            renderStaticMap(cityKey, rows);
            return;
        }

        facilityMarkers.clearLayers();
        Object.keys(markersByFacility).forEach(k => delete markersByFacility[k]);
        const facilities = groupByFacility(rows);
        const points = [];

        facilities.forEach(facility => {
            const row = facility.row;
            const lat = Number(row.latitude);
            const lng = Number(row.longitude);
            if (!Number.isFinite(lat) || !Number.isFinite(lng)) return;
            points.push([lat, lng]);

            const marker = L.marker([lat, lng], {
                icon: L.divIcon({
                    className: 'facility-marker-wrap',
                    html: markerHtml(row, facility.spaces.length),
                    iconSize: [34, 34],
                    iconAnchor: [17, 17],
                    popupAnchor: [0, -17]
                }),
                riseOnHover: true,
                title: row.facility_name
            }).bindPopup(facilityPopup(row, facility.spaces), { maxWidth: 320, minWidth: 240 })
              .bindTooltip(esc(row.facility_name), { sticky: true, direction: 'top', offset: [0, -18], className: 'facility-label' })
              .addTo(facilityMarkers);
            marker.on('click', () => { cityMap.setView([lat, lng], Math.max(cityMap.getZoom(), 15), { animate: true }); marker.openPopup(); });
            markersByFacility[String(row.facility_id)] = marker;
        });

        status.textContent = statusText(city, rows, facilities);
        lastPoints = points;
        fitMapToPoints(points, city);
    }

    // c1f4a17: frame the markers that are shown, instead of a fixed city center.
    function fitMapToPoints(points, city) {
        if (!cityMap) return;
        if (points.length > 1) {
            cityMap.fitBounds(L.latLngBounds(points), { padding: [40, 40], maxZoom: 14 });
        } else if (points.length === 1) {
            cityMap.setView(points[0], 14);
        } else {
            cityMap.setView(city.center, city.zoom);
        }
    }

    // Fallback for computers that cannot load the external Leaflet library.
    function renderStaticMap(cityKey, rows) {
        const city = CITY_MAPS[cityKey];
        const host = document.getElementById('city-map');
        host.innerHTML = '';

        const map = document.createElement('div');
        map.className = 'static-map';
        map.innerHTML = '<div class="static-map-title">' + esc(city.name) + ' facilities</div>';

        const info = document.createElement('div');
        info.className = 'static-map-info';
        info.innerHTML = '<strong>' + esc(city.name) + ' facilities</strong>' +
            '<div>Select a facility marker to view its spaces and open booking times.</div>';
        map.appendChild(info);

        const facilities = groupByFacility(rows);
        const scale = city.all ? 250 : 700;
        facilities.forEach(facility => {
            const row = facility.row;
            const latitude = Number(row.latitude);
            const longitude = Number(row.longitude);
            if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) return;

            const marker = document.createElement('button');
            marker.type = 'button';
            marker.className = 'static-facility-marker';
            marker.innerHTML = '<b>' + facility.spaces.length + '</b>';
            marker.style.left = Math.max(8, Math.min(92, 50 + (longitude - city.center[1]) * scale)) + '%';
            marker.style.top = Math.max(10, Math.min(90, 50 - (latitude - city.center[0]) * scale)) + '%';
            marker.title = row.facility_name;
            marker.dataset.testid = 'map-pin';
            marker.addEventListener('click', () => { info.innerHTML = facilityPopup(row, facility.spaces); });
            map.appendChild(marker);
        });

        host.appendChild(map);
        document.getElementById('map-status').textContent = statusText(city, rows, facilities);
    }

    /** One line per space: bookable times from the booking rules, or walk-in by access policy. */
    function availabilityHtml(space) {
        const a = availability && availability[String(space.space_id)];
        if (!a) return '<span class="popup-availability muted">Availability unknown</span>';
        if (!a.reservable) return '<span class="popup-availability walkin" data-testid="map-availability">Walk-in only</span>';
        if (!Number(a.open_slots)) return '<span class="popup-availability none" data-testid="map-availability">No open times</span>';
        return '<span class="popup-availability open" data-testid="map-availability">' + esc(a.open_slots) +
            ' open time' + (Number(a.open_slots) === 1 ? '' : 's') + '</span>';
    }

    /** Popup for one facility: each space links to its availability; public events there link to Events. */
    function directionsUrl(latitude, longitude) {
        return 'https://www.google.com/maps/dir/?api=1&destination=' +
            encodeURIComponent(latitude + ',' + longitude);
    }

    function facilityPopup(row, spaces) {
        const items = spaces.map(space => {
            const events = publicEvents.filter(e => e.space_name === space.space_name && e.facility_name === row.facility_name);
            const evLinks = events.map(e =>
                '<div class="map-event"><a data-testid="map-event-link" href="events#event-card-' + encodeURIComponent(e.event_id) + '">&#128197; ' +
                esc(e.title) + '</a></div>').join('');
            return '<li class="popup-space-item"><div class="popup-space-line">' +
                '<a data-testid="map-space-link" href="availability.html?space_id=' + encodeURIComponent(space.space_id) + '">' +
                esc(space.space_name) + '</a>' + availabilityHtml(space) + '</div>' + evLinks + '</li>';
        }).join('');
        return '<div class="map-popup"><strong>' + esc(row.facility_name) + '</strong>' +
            '<div class="map-popup-address">' + esc(row.address) + ', ' + esc(row.city_name) + ', ' + esc(row.state) + '</div>' +
            '<a class="map-directions" href="' + directionsUrl(row.latitude, row.longitude) +
            '" target="_blank" rel="noopener">Get directions &rarr;</a>' +
            '<div class="map-popup-label">Spaces &middot; upcoming open booking times</div><ul>' + items + '</ul></div>';
    }

    // c1f4a17 (Rishil Patel): directory of the spaces shown on the map.
    function renderSpaceDirectory(rows, city) {
        const directory = document.getElementById('map-space-directory');
        const count = document.getElementById('map-space-count');
        count.textContent = rows.length + ' space' + (rows.length === 1 ? '' : 's') + ' in ' + city.name;
        if (!rows.length) {
            directory.innerHTML = '<p class="empty-state">No mapped spaces in ' + esc(city.name) + ' yet.</p>';
            return;
        }
        directory.innerHTML = rows.map((row, index) =>
            '<a class="map-space-row" data-testid="map-directory-row" href="availability.html?space_id=' +
            encodeURIComponent(row.space_id) + '">' +
            '<span class="space-number">' + (index + 1) + '</span>' +
            '<span class="map-space-main"><strong>' + esc(row.space_name) + '</strong>' +
            '<small>' + esc(row.facility_name) + (city.all ? ' &middot; ' + esc(row.city_name) : '') + '</small></span>' +
            availabilityHtml(row) +
            '<span class="map-space-arrow">&rarr;</span>' +
            '</a>').join('');
    }

    function focusFacility(facilityId) {
        const marker = markersByFacility[String(facilityId)];
        if (!marker || !cityMap) return;
        cityMap.setView(marker.getLatLng(), 16);
        marker.openPopup();
    }

    function resetMapView() {
        fitMapToPoints(lastPoints, CITY_MAPS[currentCity]);
    }

    function cityKeyFor(name) {
        return Object.keys(CITY_MAPS).find(k => CITY_MAPS[k].name.toLowerCase() === String(name).toLowerCase());
    }

    (function fillCityPickers() {
        const mapCity = document.getElementById('map-city');
        Object.entries(CITY_MAPS).forEach(([key, c]) => mapCity.add(new Option(c.name, key)));
        mapCity.addEventListener('change', () => showCityMap(mapCity.value));
    })();

    // Badge colour by the category the server derives (SpaceAccess): any fee is amber.
    function accessBadge(r) { return r.pay_to_play ? 'amber' : (r.reservable ? 'slate' : 'green'); }

    // FR-01: Search by Space (partial name, city, type, open slots on a date)
    async function runSearch() {
        const el = document.getElementById('search-result');
        el.innerHTML = '<p class="result-meta">Searching...</p>';
        const params = new URLSearchParams({
            q: document.getElementById('q').value.trim(),
            city: document.getElementById('city').value,
            type: document.getElementById('type').value,
            date: document.getElementById('date').value,
            access: document.getElementById('access').value,
            booking: document.getElementById('booking').value,
            available: document.getElementById('available').checked ? '1' : ''
        });
        let data;
        try {
            const res = await fetch('api/spaces/search?' + params.toString());
            data = await res.json();
            if (!res.ok) throw new Error(data.error || 'Search failed.');
        } catch (e) {
            el.innerHTML = '<p class="err-state">' + esc(e.message) + '</p>';
            return;
        }
        fillFilterOptions(data);
        await loadFavState();
        if (!data.rows.length) {
            el.innerHTML = '<p class="empty-state" data-testid="search-empty">No spaces match these filters.</p>';
            return;
        }
        el.innerHTML = '<p class="result-meta" data-testid="search-count">' + data.rows.length + ' space' + (data.rows.length === 1 ? '' : 's') + '</p>' +
            '<div class="table-scroll"><table class="data"><thead><tr><th>Space</th><th>Type</th><th>Facility</th><th>City</th><th>Access</th><th>Open slots</th>' + (favUser ? '<th>Favorite</th>' : '') + '</tr></thead><tbody>' +
            data.rows.map(r => '<tr class="map-result-row" data-testid="search-row" data-space-id="' + esc(r.space_id) + '" title="Show on map">' +
                '<td><a href="#" onclick="event.preventDefault(); showDetails(' + Number(r.space_id) + ')">' + esc(r.space_name) + '</a></td>' +
                '<td>' + esc(r.space_type) + '</td><td>' + esc(r.facility_name) + '</td><td>' + esc(r.city_name) + '</td>' +
                '<td><span class="badge ' + accessBadge(r) + '">' + esc(r.access_label) + '</span></td>' +
                '<td>' + (r.reservable ? esc(r.open_slots) : 'Walk-in') + '</td>' +
                (favUser ? '<td>' + favButton(r.space_id) + '</td>' : '') + '</tr>').join('') +
            '</tbody></table></div>';
        el.querySelectorAll('tr[data-space-id]').forEach((tr, i) => {
            tr.addEventListener('click', () => {
                const row = data.rows[i];
                const key = cityKeyFor(row.city_name);
                if (currentCity !== 'all' && key && key !== currentCity) {
                    showCityMap(key);
                    setTimeout(() => focusFacility(findFacilityId(row)), 800);
                } else {
                    focusFacility(findFacilityId(row));
                }
            });
        });
    }

    function findFacilityId(row) { return facilityIdsByName[row.facility_name]; }

    let filtersFilled = false;
    function fillFilterOptions(data) {
        if (filtersFilled) return;
        filtersFilled = true;
        if (document.getElementById('type').options.length > 1) return;   // rendered by ExplorePageServlet
        const city = document.getElementById('city');
        Object.values(CITY_MAPS).filter(c => !c.all).forEach(c => city.add(new Option(c.name, c.name)));
        const type = document.getElementById('type');
        (data.types || []).filter(Boolean).forEach(t => type.add(new Option(t, t)));
    }

    // FR-5: all active spaces with access labels, as cards
    async function loadSpaces() {
        const el = document.getElementById('spaces-result');
        el.innerHTML = '<p class="result-meta">Loading...</p>';
        const data = await fetchFr(5);
        await loadFavState();
        renderCards(el, data, row => {
            return `
                <div class="tile" data-testid="space-tile" data-space-id="${esc(row['space_id'])}" onclick="showDetails(${esc(row['space_id'])})">
                    <h3>${esc(row['space_name'])}</h3>
                    <div class="meta">${esc(row['facility_name'])}</div>
                    <div style="margin-top:.6rem;display:flex;justify-content:space-between;align-items:center;">
                        <span class="badge ${accessBadge(row)}">${esc(row['category'])}</span>
                        <span class="meta">${esc(row['access_label'])}</span>
                    </div>
                    <div style="margin-top:.6rem;font-size:.82rem;display:flex;gap:1rem;align-items:center;">
                        <a href="availability.html?space_id=${esc(row['space_id'])}"
                           onclick="event.stopPropagation()">Check availability &rarr;</a>
                        ${favButton(row['space_id'])}
                    </div>
                </div>`;
        });
    }

    // FR-8: favorite / unfavorite a space. Signed-in users of every role get the button;
    // guests get none (the servlet also answers 401 without a session).
    // Uses the existing UserServlet calls: GET, POST and DELETE /api/user/favorites.
    let favUser = null;          // signed-in user, or null for a guest
    let favSet = new Set();      // space_ids this user has favorited
    let favStatePromise = null;
    function loadFavState() {
        if (!favStatePromise) {
            favStatePromise = (async () => {
                favUser = await Auth.getMe();
                favSet = new Set();
                if (!favUser) return;
                try {
                    const res = await fetch('api/user/favorites');
                    if (res.ok) {
                        const data = await res.json();
                        (data.rows || []).forEach(r => favSet.add(Number(r.space_id)));
                    }
                } catch (e) { console.warn('Could not load favorites', e); }
            })();
        }
        return favStatePromise;
    }

    function favButton(spaceId) {
        if (!favUser) return '';
        const id = Number(spaceId);
        const on = favSet.has(id);
        return '<button type="button" class="btn btn-ghost fav-toggle' + (on ? ' is-fav' : '') + '"'
            + ' style="padding:.2rem .5rem;font-size:.78rem;"'
            + ' data-testid="favorite-' + id + '" data-fav-space="' + id + '" aria-pressed="' + on + '"'
            + ' title="' + (on ? 'Remove from favorites' : 'Add to favorites') + '"'
            + ' onclick="event.stopPropagation(); event.preventDefault(); toggleFavorite(' + id + ')">'
            + (on ? '&#9733; Favorited' : '&#9734; Favorite') + '</button>';
    }

    function refreshFavButtons(spaceId) {
        document.querySelectorAll('[data-fav-space="' + spaceId + '"]').forEach(b => {
            b.outerHTML = favButton(spaceId);
        });
    }

    async function toggleFavorite(spaceId) {
        await loadFavState();
        if (!favUser) return;
        const id = Number(spaceId);
        const removing = favSet.has(id);
        try {
            const res = removing
                ? await fetch('api/user/favorites?space_id=' + id, { method: 'DELETE' })
                : await fetch('api/user/favorites', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ space_id: id })
                });
            const data = await res.json().catch(() => ({}));
            if (res.status === 401) {
                alert('Your session ended. Please sign in again.');
                window.location.href = 'login.html?next=explore.html';
                return;
            }
            if (!res.ok) { alert(data.error || 'Could not update favorite.'); return; }
            if (removing) favSet.delete(id); else favSet.add(id);
            refreshFavButtons(id);
        } catch (e) {
            alert('Could not update favorite.');
        }
    }

    // FR-2: full detail for one space, in a modal
    async function showDetails(spaceId) {
        const modal = document.getElementById('modal');
        const body = document.getElementById('modal-body');
        document.getElementById('modal-title').textContent = 'Space details';
        body.innerHTML = '<p class="result-meta">Loading...</p>';
        modal.classList.add('open');

        const data = await fetchFr(2, { space_id: spaceId });
        if (data.error) { body.innerHTML = '<p class="err-state">' + esc(data.error) + '</p>'; return; }
        if (!data.rows || data.rows.length === 0) { body.innerHTML = '<p class="empty-state">No such space.</p>'; return; }

        const r = data.rows[0];
        await loadFavState();
        document.getElementById('modal-title').textContent = r['space_name'];
        const rows = [
            ['Type', r['space_type']],
            ['Category', r['category']],
            ['Access and booking', r['access_label']],
            ...(r['description'] ? [['Description', r['description']]] : []),
            ['Facility', r['facility_name']],
            ['Address', r['address']],
            ['City', r['city_name'] + ', ' + r['state']]
        ];
        body.innerHTML =
            rows.map(([k, v]) => `<div class="detail-row"><span class="k">${esc(k)}</span><span class="v">${esc(v)}</span></div>`).join('')
            + (favUser ? `<div style="margin-top:1rem;">${favButton(r['space_id'])}</div>` : '')
            + `<div style="margin-top:1.2rem;"><a class="btn btn-primary btn-block" href="availability.html?space_id=${esc(r['space_id'])}">Check availability</a></div>`;
    }

    function closeModal() { document.getElementById('modal').classList.remove('open'); }
    document.addEventListener('keydown', e => { if (e.key === 'Escape') closeModal(); });

    window.addEventListener('DOMContentLoaded', () => {
        initMap();
        showCityMap('all');
        runSearch();
        loadSpaces();
    });
