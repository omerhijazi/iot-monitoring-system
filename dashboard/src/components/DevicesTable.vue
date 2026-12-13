<script setup>
import { ago, money } from '../format'

defineProps({ rows: { type: Array, default: () => [] } })
const emit = defineEmits(['select'])

const statusColor = (status) => (status === 'ONLINE' ? 'success' : 'grey')
const uptimeColor = (percent) => (percent == null ? 'grey' : percent >= 95 ? 'success' : percent >= 80 ? 'warning' : 'error')
</script>

<template>
  <v-card>
    <v-card-title>Devices</v-card-title>
    <v-table hover>
      <thead>
        <tr>
          <th>Name</th>
          <th>Location</th>
          <th>Status</th>
          <th>Last seen</th>
          <th class="text-right">Sales</th>
          <th class="text-right">Revenue</th>
          <th class="text-right">Uptime</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="!rows.length">
          <td colspan="7" class="text-center text-medium-emphasis pa-6">No devices yet. Start the simulator.</td>
        </tr>
        <tr v-for="d in rows" :key="d.id" style="cursor: pointer" @click="emit('select', d.id)">
          <td>{{ d.name }}</td>
          <td>{{ d.location }}</td>
          <td><v-chip size="small" :color="statusColor(d.status)">{{ d.status }}</v-chip></td>
          <td>{{ ago(d.lastSeenAt) }}</td>
          <td class="text-right">{{ d.sales?.successfulSales ?? 0 }}</td>
          <td class="text-right">{{ money(d.sales?.revenue) }}</td>
          <td class="text-right">
            <v-chip v-if="d.uptime?.uptimePercent != null" size="small" variant="tonal" :color="uptimeColor(d.uptime.uptimePercent)">
              {{ d.uptime.uptimePercent.toFixed(1) }}%
            </v-chip>
            <span v-else>—</span>
          </td>
        </tr>
      </tbody>
    </v-table>
  </v-card>
</template>