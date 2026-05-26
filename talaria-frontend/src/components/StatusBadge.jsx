import "./StatusBadge.css";

const labels = {
    CREATED: "Created",
    PREPARING: "Preparing",
    PICKED_UP: "Picked up",
    DELIVERED: "Delivered",
    CANCELLED: "Cancelled",
};
const cls = {
    CREATED: "created",
    PREPARING: "preparing",
    PICKED_UP: "picked-up",
    DELIVERED: "delivered",
    CANCELLED: "cancelled",
};

export default function StatusBadge({status}) {
    return (
        <span className={`status-badge status-${cls[status] ?? "created"}`}>
      {labels[status] ?? status}
    </span>
    );
}