<script setup>
import { computed } from 'vue'
import { Bar } from 'vue-chartjs'
import { Chart as ChartJS, BarElement, CategoryScale, LinearScale, Tooltip } from 'chart.js'

ChartJS.register(BarElement, CategoryScale, LinearScale, Tooltip)

const props = defineProps({ rows: { type: Array, default: () => [] } })

const chartData = computed(() => ({
  labels: props.rows.map((r) => r.date.slice(5)), // MM-DD
  datasets: [{
    label: 'Revenue',
    data: props.rows.map((r) => Number(r.revenue)),
    backgroundColor: '#6750A4',
    borderRadius: 4,
  }],
}))

const options = {
  responsive: true,
  maintainAspectRatio: false,
  animation: false, // no re-animation on every refresh
  plugins: { legend: { display: false } },
  scales: { y: { beginAtZero: true } },
}
</script>

<template>
  <v-card>
    <v-card-title>Daily revenue</v-card-title>
    <v-card-text>
      <div style="height: 260px">
        <Bar :data="chartData" :options="options" />
      </div>
    </v-card-text>
  </v-card>
</template>