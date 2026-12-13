<script setup>
import { computed } from 'vue'
import { money } from '../format'

const props = defineProps({
  summary: Object,
  lowStockCount: { type: Number, default: 0 },
})

const cards = computed(() => {
  const s = props.summary
  return [
    { label: 'Revenue', value: s ? money(s.revenue) : '—', hint: s ? `${s.successfulSales} sales` : '', color: 'primary' },
    { label: 'Units sold', value: s ? s.unitsSold : '—', hint: 'successful payments', color: 'primary' },
    { label: 'Failed payments', value: s ? s.failedPayments : '—', hint: 'no stock consumed', color: s?.failedPayments ? 'warning' : 'success' },
    { label: 'Devices online', value: s ? `${s.devicesOnline} / ${s.devicesTotal}` : '—', hint: 'right now', color: s && s.devicesOnline < s.devicesTotal ? 'warning' : 'success' },
    { label: 'Low stock items', value: props.lowStockCount, hint: 'at or below threshold', color: props.lowStockCount ? 'error' : 'success' },
  ]
})
</script>

<template>
  <v-row>
    <v-col v-for="card in cards" :key="card.label" cols="12" sm="6" md>
      <v-card variant="tonal" :color="card.color">
        <v-card-text>
          <div class="text-caption">{{ card.label }}</div>
          <div class="text-h5 font-weight-bold">{{ card.value }}</div>
          <div class="text-caption">{{ card.hint }}</div>
        </v-card-text>
      </v-card>
    </v-col>
  </v-row>
</template>