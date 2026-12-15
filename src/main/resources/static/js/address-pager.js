/* BadStore – phân trang danh sách địa chỉ giao hàng (4 dòng/trang).
   Chỉ ẨN dòng bằng .hidden, KHÔNG remove khỏi DOM: mỗi dòng chứa form
   "Đặt mặc định" / "Xoá" riêng, remove là mất nút và mất dữ liệu.
   Pager được chèn BÊN TRONG khối data-address-list (col-lg-7), không phải
   làm anh em của nó – chèn vào .row sẽ phá lưới 7/5 của Bootstrap.
   Không có JS ⇒ pager ẩn, danh sách hiện đủ như cũ. */
(function () {
    'use strict';

    var PAGE_SIZE = 4;
    var STORE_KEY = 'badstore.addressPage';
    var COUNT_KEY = 'badstore.addressCount';
    var MAX_NUMBERS = 7;

    var list = document.querySelector('[data-address-list]');
    if (!list) { return; }

    var rows = Array.prototype.slice.call(list.querySelectorAll('[data-address-row]'));
    if (!rows.length) { return; }

    var page = 1;
    var pager = null, pagesBox = null, meta = null, prevBtn = null, nextBtn = null;

    function totalPages() {
        return Math.max(1, Math.ceil(rows.length / PAGE_SIZE));
    }

    function clamp(value) {
        var max = totalPages();
        var n = parseInt(value, 10);
        if (isNaN(n) || n < 1) { return 1; }
        return n > max ? max : n;
    }

    function remember() {
        try {
            window.sessionStorage.setItem(STORE_KEY, String(page));
            window.sessionStorage.setItem(COUNT_KEY, String(rows.length));
        } catch (e) { /* chế độ riêng tư */ }
    }

    function recalled() {
        try { return window.sessionStorage.getItem(STORE_KEY); } catch (e) { return null; }
    }

    function recalledCount() {
        try { return parseInt(window.sessionStorage.getItem(COUNT_KEY), 10); } catch (e) { return NaN; }
    }

    /* Đang sửa địa chỉ nào thì mở đúng trang chứa nó – nếu không, form bên phải
       sửa một dòng mà danh sách bên trái không hề hiện dòng đó. */
    function pageOfEdit() {
        var editId = list.getAttribute('data-edit-id');
        if (!editId) { return null; }
        for (var i = 0; i < rows.length; i++) {
            if (rows[i].getAttribute('data-address-id') === String(editId)) {
                return Math.floor(i / PAGE_SIZE) + 1;
            }
        }
        return null;
    }

    function el(tag, className, text) {
        var node = document.createElement(tag);
        if (className) { node.className = className; }
        if (text != null) { node.textContent = text; }
        return node;
    }

    function icon(name) {
        var i = el('i', 'bi ' + name);
        i.setAttribute('aria-hidden', 'true');
        return i;
    }

    function build() {
        pager = el('nav', 'addr-pager');
        pager.setAttribute('aria-label', 'Phân trang địa chỉ giao hàng');

        prevBtn = el('button', 'addr-pager-step');
        prevBtn.type = 'button';
        prevBtn.setAttribute('aria-label', 'Trang trước');
        prevBtn.appendChild(icon('bi-chevron-left'));
        prevBtn.addEventListener('click', function () { go(page - 1, true); });

        pagesBox = el('div', 'addr-pager-pages');

        nextBtn = el('button', 'addr-pager-step');
        nextBtn.type = 'button';
        nextBtn.setAttribute('aria-label', 'Trang sau');
        nextBtn.appendChild(icon('bi-chevron-right'));
        nextBtn.addEventListener('click', function () { go(page + 1, true); });

        pager.appendChild(prevBtn);
        pager.appendChild(pagesBox);
        pager.appendChild(nextBtn);

        meta = el('p', 'addr-pager-meta');
        meta.setAttribute('role', 'status');
        meta.setAttribute('aria-live', 'polite');

        pager.addEventListener('keydown', function (event) {
            if (event.key === 'ArrowLeft') { event.preventDefault(); go(page - 1, true); }
            else if (event.key === 'ArrowRight') { event.preventDefault(); go(page + 1, true); }
        });

        list.appendChild(pager);
        list.appendChild(meta);
    }

    function numbers() {
        var max = totalPages();
        if (max <= MAX_NUMBERS) {
            var all = [];
            for (var i = 1; i <= max; i++) { all.push(i); }
            return all;
        }
        var out = [1];
        var from = Math.max(2, page - 1);
        var to = Math.min(max - 1, page + 1);
        if (from > 2) { out.push('…'); }
        for (var j = from; j <= to; j++) { out.push(j); }
        if (to < max - 1) { out.push('…'); }
        out.push(max);
        return out;
    }

    function renderNumbers() {
        pagesBox.innerHTML = '';
        numbers().forEach(function (item) {
            if (item === '…') {
                var gap = el('span', 'addr-pager-gap', '…');
                gap.setAttribute('aria-hidden', 'true');
                pagesBox.appendChild(gap);
                return;
            }
            var b = el('button', 'addr-pager-num', String(item));
            b.type = 'button';
            b.setAttribute('aria-label', 'Trang ' + item);
            if (item === page) {
                b.classList.add('is-current');
                b.setAttribute('aria-current', 'page');
            }
            b.addEventListener('click', function () { go(item, true); });
            pagesBox.appendChild(b);
        });
    }

    function apply() {
        var start = (page - 1) * PAGE_SIZE;
        var end = Math.min(start + PAGE_SIZE, rows.length);
        var shown = 0;

        rows.forEach(function (row, index) {
            var visible = index >= start && index < end;
            row.hidden = !visible;
            row.classList.remove('addr-row-in');
            if (visible) {
                row.style.animationDelay = (shown * 45) + 'ms';
                void row.offsetWidth;   // ép reflow để animation chạy lại mỗi lần đổi trang
                row.classList.add('addr-row-in');
                shown++;
            } else {
                row.style.animationDelay = '';
            }
        });

        prevBtn.disabled = page <= 1;
        nextBtn.disabled = page >= totalPages();
        renderNumbers();
        meta.textContent = 'Trang ' + page + '/' + totalPages()
            + ' · địa chỉ ' + (start + 1) + '–' + end + ' trong ' + rows.length;
        remember();
    }

    function go(target, scroll) {
        var next = clamp(target);
        if (next === page) { return; }
        page = next;
        apply();
        if (!scroll) { return; }
        /* Trên điện thoại pager nằm dưới danh sách: không cuộn lên thì người dùng
           bấm "trang sau" mà tưởng như không có gì xảy ra. */
        var box = list.getBoundingClientRect();
        if (box.top < 0 || box.top > window.innerHeight * 0.6) {
            list.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
    }

    build();
    /* Vừa THÊM địa chỉ (số dòng tăng) ⇒ nhảy tới trang cuối để thấy dòng mới.
       Đang SỬA ⇒ ưu tiên trang chứa dòng đó. Còn lại ⇒ nhớ trang lần trước. */
    var grew = rows.length > recalledCount();
    page = clamp(pageOfEdit() || (grew ? totalPages() : recalled()) || 1);
    apply();
})();