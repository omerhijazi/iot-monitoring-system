<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { api } from '../api'
import { ago, clock, money } from '../format'

const props = defineProps({ device: Object })
const emit = defineEmits(['close'])

const tab = ref('inventory')
const inventory = ref([])
const transactions = ref([])
const telemetry = ref([])
const error = ref(null)
let timer

const productNames = computed(() => new Map(inventory.value.map((i) => [i.productId, i.productName])))

async function load() {
  const id = props.device?.id
  if (!id) return
  try {
    const [inv, tx, events] = await Promise.all([api.inventory(id), api.transactions(id), api.telemetry(id)])
    if (props.device?.id !== id) return // dialog switched or closed while loading
    inventory.value = inv
    transactions.value = tx
    telemetry.value = events
    error.value = null
  } catch (e) {
    error.value = e.message
  }
}

watch(
  () => props.device?.id,
  (id) => {
    clearInterval(timer)
    inventory.value = []
    transactions.value = []
    telemetry.value = []
    error.value = null
    tab.value = 'inventory'
    if (id) {
      load()
      timer = setInterval(load, 5000)
    }
  },
  { immediate: true }
)

onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <v-dialog :model-value="!!device" max-width="900" scrollable @update:model-value="emit('close')">
    <v-card v-if="device">
      <v-card-title class="d-flex align-center pt-4">
        <span>{{ device.name }}</span>
        <v-chip class="ml-3" size="small" :color="device.status === 'ONLINE' ? 'success' : 'grey'">{{ device.status }}</v-chip>
        <v-spacer />
        <v-btn icon="mdi-close" variant="text" @click="emit('close')" />
      </v-card-title>
      <v-card-subtitle>{{ device.location }} · {{ device.serialNumber }} · last seen {{ ago(device.lastSeenAt) }}</v-card-subtitle>

      <v-tabs v-model="tab" class="mt-2">
        <v-tab value="inventory">Inventory</v-tab>
        <v-tab value="transactions">Transactions</v-tab>
        <v-tab value="telemetry">Telemetry</v-tab>
      </v-tabs>
      <v-divider />

      <v-card-text style="height: 420px">
        <v-alert v-if="error" type="error" variant="tonal" class="mb-3">{{ error }}</v-alert>

        <v-window v-model="tab">
          <v-window-item value="inventory">
            <v-table>
              <thead><tr><th>Product</th><th>Stock</th><th style="width: 40%"></th></tr></thead>
              <tbody>
                <tr v-for="i in inventory" :key="i.productId">
                  <td>
                    {{ i.productName }}
                    <div class="text-caption text-medium-emphasis">{{ i.sku }}</div>
                  </td>
                  <td>{{ i.quantity }} / {{ i.capacity }}</td>
                  <td>
                    <v-progress-linear
                      :model-value="(i.quantity / i.capacity) * 100"
                      :color="i.lowStock ? 'error' : 'success'"
                      height="10"
                      rounded
                    />
                  </td>
                </tr>
              </tbody>
            </v-table>
          </v-window-item>

          <v-window-item value="transactions">
            <v-table>
              <thead><tr><th>Time</th><th>Product</th><th class="text-right">Qty</th><th class="text-right">Amount</th><th>Payment</th></tr></thead>
              <tbody>
                <tr v-for="t in transactions" :key="t.id">
                  <td>{{ clock(t.occurredAt) }}</td>
                  <td>{{ productNames.get(t.productId) ?? `#${t.productId}` }}</td>
                  <td class="text-right">{{ t.quantity }}</td>
                  <td class="text-right">{{ money(t.amount) }}</td>
                  <td><v-chip size="small" :color="t.paymentStatus === 'SUCCESS' ? 'success' : 'warning'">{{ t.paymentStatus }}</v-chip></td>
                </tr>
              </tbody>
            </v-table>
          </v-window-item>

          <v-window-item value="telemetry">
            <v-table>
              <thead><tr><th>Time</th><th>Type</th><th>Payload</th></tr></thead>
              <tbody>
                <tr v-for="e in telemetry" :key="e.id">
                  <td>{{ clock(e.receivedAt) }}</td>
                  <td><v-chip size="small" :color="e.eventType === 'ERROR' ? 'error' : undefined">{{ e.eventType }}</v-chip></td>
                  <td><code>{{ JSON.stringify(e.payload) }}</code></td>
                </tr>
              </tbody>
            </v-table>
          </v-window-item>
        </v-window>
      </v-card-text>
    </v-card>
  </v-dialog>
</template>