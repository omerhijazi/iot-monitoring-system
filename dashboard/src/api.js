async function get(path, params = {}) {
    const query = new URLSearchParams(
        Object.entries(params).filter(([, value]) => value != null && value !== '')
    )
    const url = `/api${path}` + (query.size ? `?${query}` : '')
    const response = await fetch(url)
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}))
        throw new Error(problem.detail || `HTTP ${response.status}`)
    }
    return response.json()
}

export const api = {
    devices: () => get('/devices'),
    inventory: (id) => get(`/devices/${id}/inventory`),
    transactions: (id) => get(`/devices/${id}/transactions`),
    telemetry: (id) => get(`/devices/${id}/telemetry`),
    lowStock: () => get('/inventory/low-stock'),
    summary: (params) => get('/reports/summary', params),
    dailySales: (params) => get('/reports/daily-sales', params),
    topProducts: (params) => get('/reports/top-products', params),
    salesByDevice: (params) => get('/reports/sales-by-device', params),
    uptime: (params) => get('/reports/uptime', params),
}