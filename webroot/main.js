import { exec } from 'ax://kernelsu.js/';

const id = document.querySelector('meta[name="plugin-id"]').content;
const fields = document.querySelector('#selector fieldset');
const variants = [...fields.querySelectorAll('input[name="variant"]')];
const saved = document.querySelector('#saved');
const status = document.querySelector('#status');
const expiry = document.querySelector('#expiry');
let busy = false;
let installed = '';

async function run(operation, selection = '') {
    if (!/^cheos_drone_(vertical|horizontal)$/.test(id)) throw new Error('ID plugin tidak valid.');
    const result = await exec(`sh "$AXERONDIR/plugins/${id}/patch.sh" ${operation} ${selection}`);
    if (result.errno !== 0) throw new Error(result.stderr?.trim() || 'Operasi tidak berhasil.');
    return result.stdout.trim();
}

function showStatus(message = '', error = false) {
    status.textContent = message;
    status.toggleAttribute('data-error', error);
}

async function refresh() {
    fields.disabled = true;
    try {
        const [mode, previous, active, deadline, targetCount, packageList] = (await run('status')).split(/\r?\n/);
        const packages = packageList ? packageList.split(', ') : [];
        installed = targetCount !== undefined && !packages.length ? '' : (active || '');
        for (const input of variants) input.checked = input.value === (installed || previous);
        fields.disabled = mode !== 'ON';
        saved.textContent = installed ? `Drone ${installed} terpasang.`
            : mode === 'ON' ? 'Pilih Drone 1–5 untuk langsung memasang.'
            : 'Aktifkan plugin (ON) di AxManager untuk memasang Drone.';
        if (installed && Number(targetCount) > 1) {
            saved.textContent += ` Berhasil di ${packages.length}/${targetCount} package: ${packages.join(', ')}.`;
        }
        expiry.textContent = deadline ? `Kedaluwarsa: ${deadline}` : '';
    } catch (error) {
        showStatus(error.message, true);
    }
}

async function update(selection) {
    if (busy) return;
    busy = true;
    if (selection) {
        fields.disabled = true;
        showStatus(`Memasang Drone ${selection}…`);
        try {
            await run('select', selection);
            showStatus();
        } catch (error) {
            showStatus(error.message, true);
        }
    }
    try {
        await refresh();
    } finally {
        busy = false;
    }
}

fields.addEventListener('click', event => {
    const selection = event.target.value;
    if (!fields.disabled && /^[1-5]$/.test(selection) && selection !== installed) update(selection);
});
fields.addEventListener('change', event => {
    const selection = event.target.value;
    if (!fields.disabled && /^[1-5]$/.test(selection) && selection !== installed) update(selection);
});

// =====================================================
// Launch MLBB
// =====================================================
const launchBtn = document.getElementById('launchGame');

async function launchMLBB() {
    if (!launchBtn || launchBtn.classList.contains('loading')) return;

    launchBtn.classList.remove('success', 'error');
    launchBtn.classList.add('loading');
    launchBtn.querySelector('.btn-text').textContent = 'LAUNCHING';

    const pkgCandidates = [
        'com.mobile.legends',
        'com.mobilelegends.hwag',
        'com.hhgame.mlbbvn',
        'com.mobile.legends.usa',
        'com.moonton.moba.cn',
    ];

    let launchedPkg = '';
    for (const pkg of pkgCandidates) {
        try {
            await exec(`monkey -p ${pkg} -c android.intent.category.LAUNCHER 1`);
            launchedPkg = pkg;
            break;
        } catch (e) { }
    }

    launchBtn.classList.remove('loading');

    if (launchedPkg) {
        launchBtn.classList.add('success');
        launchBtn.querySelector('.btn-text').textContent = 'GAME DIBUKA';
        launchBtn.querySelector('.btn-sub').textContent = launchedPkg;
        setTimeout(() => {
            launchBtn.classList.remove('success');
            launchBtn.querySelector('.btn-text').textContent = 'START GAME';
            launchBtn.querySelector('.btn-sub').textContent = 'Mobile Legends';
        }, 2500);
    } else {
        launchBtn.classList.add('error');
        launchBtn.querySelector('.btn-text').textContent = 'GAGAL';
        launchBtn.querySelector('.btn-sub').textContent = 'MLBB tidak ditemukan';
        setTimeout(() => {
            launchBtn.classList.remove('error');
            launchBtn.querySelector('.btn-text').textContent = 'START GAME';
            launchBtn.querySelector('.btn-sub').textContent = 'Mobile Legends';
        }, 3000);
    }
}

if (launchBtn) launchBtn.addEventListener('click', launchMLBB);

// =====================================================
// Clear Cache
// =====================================================
const cacheBtn = document.getElementById('clearCache');

async function clearCache() {
    if (!cacheBtn || cacheBtn.classList.contains('loading')) return;

    cacheBtn.classList.remove('success', 'error');
    cacheBtn.classList.add('loading');
    const label = cacheBtn.querySelector('.util-label');
    const original = label.textContent;
    label.textContent = 'MENGHAPUS';

    try {
        const r = await exec(`sh "$AXERONDIR/plugins/${id}/patch.sh" clear-cache`);
        cacheBtn.classList.remove('loading');
        if (r.errno === 0) {
            cacheBtn.classList.add('success');
            label.textContent = 'BERHASIL';
            showStatus('Cache berhasil dihapus.');
        } else {
            throw new Error(r.stderr?.trim() || 'Gagal hapus cache');
        }
    } catch (e) {
        cacheBtn.classList.remove('loading');
        cacheBtn.classList.add('error');
        label.textContent = 'GAGAL';
        showStatus(e.message, true);
    }

    setTimeout(() => {
        cacheBtn.classList.remove('success', 'error');
        label.textContent = original;
        refresh();
    }, 2000);
}

if (cacheBtn) cacheBtn.addEventListener('click', clearCache);

// =====================================================
// Toggle Notif
// =====================================================
const notifBtn = document.getElementById('toggleNotif');
let notifEnabled = localStorage.getItem('cheos_notif') !== '0';

function updateNotifUI() {
    if (!notifBtn) return;
    const label = notifBtn.querySelector('.util-label');
    if (notifEnabled) {
        notifBtn.classList.add('active');
        label.textContent = 'NOTIF ON';
    } else {
        notifBtn.classList.remove('active');
        label.textContent = 'NOTIF OFF';
    }
}

async function toggleNotif() {
    if (!notifBtn || notifBtn.classList.contains('loading')) return;

    notifEnabled = !notifEnabled;
    localStorage.setItem('cheos_notif', notifEnabled ? '1' : '0');
    updateNotifUI();

    notifBtn.classList.add('loading');
    try {
        if (notifEnabled) {
            await exec(`sh "$AXERONDIR/plugins/${id}/patch.sh" notify`);
            showStatus('Notifikasi diaktifkan.');
        } else {
            await exec(`cmd notification post -t "Cheos Drone" cheos_drone ""`);
            showStatus('Notifikasi dimatikan.');
        }
    } catch (e) {
        showStatus(e.message, true);
    }
    notifBtn.classList.remove('loading');
}

if (notifBtn) {
    updateNotifUI();
    notifBtn.addEventListener('click', toggleNotif);
}

// Init
await update();
setInterval(() => update(), 30_000);