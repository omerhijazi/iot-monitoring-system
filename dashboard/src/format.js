const dayFormat = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Riyadh' }) // en-CA gives YYYY-MM-DD
const moneyFormat = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'SAR' })

/** Date string (YYYY-MM-DD) in the same time zone the backend uses for reports. */
export function riyadhDate(daysAgo = 0) {
    return dayFormat.format(new Date(Date.now() - daysAgo * 86_400_000))
}

export function money(value) {
    return moneyFormat.format(Number(value ?? 0))
}

export function clock(iso) {
    return iso ? new Date(iso).toLocaleTimeString() : '—'
}

export function ago(iso) {
    if (!iso) return 'never'
    const seconds = Math.round((Date.now() - new Date(iso).getTime()) / 1000)
    if (seconds < 5) return 'just now'
    if (seconds < 60) return `${seconds}s ago`
    if (seconds < 3600) return `${Math.floor(seconds / 60)}m ago`
    if (seconds < 86_400) return `${Math.floor(seconds / 3600)}h ago`
    return `${Math.floor(seconds / 86_400)}d ago`
}