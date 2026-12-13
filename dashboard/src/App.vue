<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { api } from './api'
import { money, riyadhDate } from './format'
import SummaryCards from './components/SummaryCards.vue'
import SalesChart from './components/SalesChart.vue'
import DevicesTable from './components/DevicesTable.vue'
import DeviceDialog from './components/DeviceDialog.vue'

const rangeOptions = [
  { title: 'Last 7 days', value: 7 },
  { title: 'Last 14 days', value: 14 },
  { title: 'Last 30 days', value: 30 },
]
const rangeDays = ref(7)

const devices = ref([])
const summary = ref(null)
const lowStock = ref([])
const daily = ref([])
const topProducts = ref([])
const salesByDevice = ref([])
const uptime = ref([])
const error = ref(null)
const lastUpdated = ref(null)
const selectedId = ref(null)

const rangeParams = () => ({ from: riyadhDate(rangeDays.value - 1) })

// Cheap, fast-changing data: refreshed often
async function refreshLive() {
  try {
    const [d, s, ls] = await Promise.all([api.devices(), api.summary(rangeParams()), api.lowStock()])
    devices.value = d
    summary.value = s.data
    lowStock.value = ls
    lastUpdated.value = new Date()
    error.value = null
  } catch (e) {
    error.value = `Cannot load live data: ${e.message}`
  }
}

// Heavier aggregations: refreshed less often
async function refreshReports() {
  try {
    const p = rangeParams()
    const [dl, tp, sd, up] = await Promise.all([
      api.dailySales(p),
      api.topProducts({ ...p, limit: 5 }),
      api.salesByDevice(p),
      api.uptime(p),
    ])
    daily.value = dl.data
    topProducts.value = tp.data
    salesByDevice.value = sd.data
    uptime.value = up.data
  } catch (e) {
    error.value = `Cannot load reports: ${e.message}`
  }
}

const rows = computed(() => {
  const sales = new Map(salesByDevice.value.map((s) => [s.deviceId, s]))
  const up = new Map(uptime.value.map((u) => [u.deviceId, u]))
  return devices.value
    .map((d) => ({ ...d, sales: sales.get(d.id), uptime: up.get(d.id) }))
    .sort((a, b) => a.name.localeCompare(b.name, undefined, { numeric: true }))
})

const selectedDevice = computed(() => devices.value.find((d) => d.id === selectedId.value) ?? null)

watch(rangeDays, () => {
  refreshLive()
  refreshReports()
})

let liveTimer
let reportTimer
onMounted(() => {
  refreshLive()
  refreshReports()
  liveTimer = setInterval(refreshLive, 5000)
  reportTimer = setInterval(refreshReports, 30000)
})
onBeforeUnmount(() => {
  clearInterval(liveTimer)
  clearInterval(reportTimer)
})
</script>

<template>
  <v-app>
    <v-app-bar flat border>
      <v-app-bar-title>IoT Monitoring System</v-app-bar-title>
      <span v-if="lastUpdated" class="text-caption text-medium-emphasis mr-4">
        Updated {{ lastUpdated.toLocaleTimeString() }}
      </span>
      <v-select
        v-model="rangeDays"
        :items="rangeOptions"
        density="compact"
        variant="outlined"
        hide-details
        class="mr-4"
        style="max-width: 170px"
      />
    </v-app-bar>

    <v-main>
      <v-container fluid class="pa-6">
        <v-alert v-if="error" type="error" variant="tonal" class="mb-4">{{ error }}</v-alert>

        <SummaryCards :summary="summary" :low-stock-count="lowStock.length" />

        <v-row class="mt-1">
          <v-col cols="12" lg="8">
            <SalesChart :rows="daily" />
          </v-col>
          <v-col cols="12" lg="4">
            <v-card height="100%">
              <v-card-title>Top products</v-card-title>
              <v-list lines="two">
                <v-list-item v-if="!topProducts.length" title="No sales in this range" />
                <v-list-item
                  v-for="(p, index) in topProducts"
                  :key="p.productId"
                  :title="`${index + 1}. ${p.name}`"
                  :subtitle="`${p.unitsSold} units · ${money(p.revenue)}`"
                />
              </v-list>
            </v-card>
          </v-col>
        </v-row>

        <v-row>
          <v-col cols="12" lg="8">
            <DevicesTable :rows="rows" @select="selectedId = $event" />
          </v-col>
          <v-col cols="12" lg="4">
            <v-card height="100%">
              <v-card-title>Low stock</v-card-title>
              <v-list lines="two">
                <v-list-item v-if="!lowStock.length" title="All machines are stocked" />
                <v-list-item
                  v-for="item in lowStock"
                  :key="`${item.deviceId}-${item.productId}`"
                  :title="item.productName"
                  :subtitle="`${item.deviceName} · ${item.quantity} / ${item.capacity} left`"
                >
                  <template #prepend>
                    <v-icon :color="item.quantity === 0 ? 'error' : 'warning'" icon="mdi-package-variant" />
                  </template>
                </v-list-item>
              </v-list>
            </v-card>
          </v-col>
        </v-row>
      </v-container>
    </v-main>

    <DeviceDialog :device="selectedDevice" @close="selectedId = null" />
  </v-app>
</template>