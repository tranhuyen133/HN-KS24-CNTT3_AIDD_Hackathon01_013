import { useEffect, useState } from "react";
import { checkInBooking, checkoutBooking, createBooking, extendBooking, fetchBookings, fetchExtensions, fetchHealth, fetchMonthlyReport, fetchZones } from "./api/bookingsApi";

const INITIAL_FORM = {
  zoneId: "1",
  customerName: "",
  startDate: "2026-12-20",
  endDate: "2026-12-21",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  ACTIVE: "Đang ngồi",
  COMPLETED: "Đã trả chỗ",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", zoneType: "", q: "" });
  const [banner, setBanner] = useState(null);
  const [extendingId, setExtendingId] = useState(null);
  const [extraDaysInput, setExtraDaysInput] = useState("1");
  const [historyData, setHistoryData] = useState(null);
  const [cardReturnedMap, setCardReturnedMap] = useState({});
  const [reportMonth, setReportMonth] = useState("2026-12");
  const [report, setReport] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchZones()
      .then((data) => setZones(data.zones))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckIn(id) {
    try {
      await checkInBooking(id);
      setBanner({ type: "ok", text: `Đã check-in đơn #${id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleExtend(id) {
    try {
      const data = await extendBooking(id, Number(extraDaysInput));
      setBanner({ type: "ok", text: `Đã gia hạn đơn #${id} (+${extraDaysInput} ngày, phí ${money(data.fee)})` });
      setExtendingId(null);
      setExtraDaysInput("1");
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleShowHistory(id) {
    try {
      const data = await fetchExtensions(id);
      setHistoryData({ bookingId: id, extensions: data.extensions || [] });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckout(id) {
    const cardReturned = cardReturnedMap[id] ?? true;
    try {
      const data = await checkoutBooking(id, cardReturned);
      const b = data.booking;
      setBanner({
        type: "ok",
        text: `Đã trả chỗ đơn #${id} (Hoàn cọc: ${money(b.refundAmount)}, Thu thêm: ${money(b.extraCharge)})`,
      });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleLoadReport() {
    try {
      const data = await fetchMonthlyReport(reportMonth);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.zoneId} onChange={(e) => setForm({ ...form, zoneId: e.target.value })}>
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({money(zone.dailyRate)}/ngày, {zone.seatCount} chỗ)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <label>
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.zoneType} onChange={(e) => changeFilter("zoneType", e.target.value)}>
            <option value="">Tất cả loại khu</option>
            <option value="OPEN">OPEN</option>
            <option value="QUIET">QUIET</option>
            <option value="PRIVATE">PRIVATE</option>
          </select>
          <input placeholder="Tìm tên khách" value={filters.q} onChange={(e) => changeFilter("q", e.target.value)} />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Khu</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê</th><th>Cọc</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.zone?.name}</td>
                <td>{booking.customerName}</td>
                <td>{booking.startDate} → {booking.endDate}</td>
                <td>{money(booking.bookingFee + booking.extensionFee)}</td>
                <td>{money(booking.deposit)}</td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td>
                  {booking.status === "RESERVED" && (
                    <button type="button" onClick={() => handleCheckIn(booking.id)}>Check-in</button>
                  )}
                  {(booking.status === "RESERVED" || booking.status === "ACTIVE") && (
                    extendingId === booking.id ? (
                      <span>
                        <input
                          type="number"
                          min="1"
                          max="10"
                          style={{ width: "60px" }}
                          value={extraDaysInput}
                          onChange={(e) => setExtraDaysInput(e.target.value)}
                        />
                        <button type="button" onClick={() => handleExtend(booking.id)}>Xác nhận</button>
                        <button type="button" onClick={() => setExtendingId(null)}>Huỷ</button>
                      </span>
                    ) : (
                      <button type="button" onClick={() => { setExtendingId(booking.id); setExtraDaysInput("1"); }}>Gia hạn</button>
                    )
                  )}
                  {booking.status === "ACTIVE" && (
                    <span>
                      <label>
                        <input
                          type="checkbox"
                          checked={cardReturnedMap[booking.id] ?? true}
                          onChange={(e) =>
                            setCardReturnedMap({ ...cardReturnedMap, [booking.id]: e.target.checked })
                          }
                        />
                        Đã trả thẻ
                      </label>
                      <button type="button" onClick={() => handleCheckout(booking.id)}>Trả chỗ</button>
                    </span>
                  )}
                  <button type="button" onClick={() => handleShowHistory(booking.id)}>Lịch sử</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {historyData && (
        <div className="card">
          <h3>Lịch sử gia hạn đơn #{historyData.bookingId}</h3>
          {historyData.extensions.length === 0 ? (
            <p>Chưa có lịch sử gia hạn.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Ngày kết thúc cũ</th><th>Ngày kết thúc mới</th><th>Số ngày</th><th>Phí</th><th>Ngày gia hạn</th>
                </tr>
              </thead>
              <tbody>
                {historyData.extensions.map((ext) => (
                  <tr key={ext.id}>
                    <td>{ext.oldEndDate}</td>
                    <td>{ext.newEndDate}</td>
                    <td>{ext.extraDays}</td>
                    <td>{money(ext.fee)}</td>
                    <td>{ext.extendedOn}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <button type="button" onClick={() => setHistoryData(null)}>Đóng</button>
        </div>
      )}

      <div className="card">
        <h3>Báo cáo doanh thu tháng</h3>
        <div className="filter-row">
          <input
            type="month"
            value={reportMonth}
            onChange={(e) => setReportMonth(e.target.value)}
          />
          <button type="button" onClick={handleLoadReport}>Xem báo cáo</button>
        </div>
        {report && (
          <table>
            <thead>
              <tr>
                <th>Loại khu</th><th>Số đơn</th><th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {["OPEN", "QUIET", "PRIVATE"].map((type) => (
                <tr key={type}>
                  <td>{type}</td>
                  <td>{report.byZoneType?.[type]?.count ?? 0}</td>
                  <td>{money(report.byZoneType?.[type]?.revenue ?? 0)}</td>
                </tr>
              ))}
              <tr>
                <td><strong>Tổng</strong></td>
                <td><strong>{report.totalCount}</strong></td>
                <td><strong>{money(report.totalRevenue)}</strong></td>
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
