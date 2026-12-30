<script setup>
import { computed } from 'vue'
const props = defineProps({ series: Array, step: Number, unit: String })
const palette = ['#1463c5', '#07966f', '#d47612']
const bounds = computed(() => {
  const all = props.series.flatMap((s) => s.values)
  return {
    min: Math.min(...all),
    max: Math.max(...all),
    count: Math.max(...props.series.map((s) => s.values.length)),
  }
})
const x = (i) => 60 + (524 * i) / Math.max(1, bounds.value.count - 1)
const y = (v) => 96 - (78 * (v - bounds.value.min)) / (bounds.value.max - bounds.value.min || 1)
const lines = computed(() => props.series.map((s) => s.values.map((v, i) => x(i) + ',' + y(v)).join(' ')))
</script>
<template>
  <div class="plot">
    <span v-for="(s, i) in series" :key="s.name" :style="{ color: palette[i] }">{{ s.name }}　</span>
    <svg viewBox="0 0 600 120">
      <path d="M60 12V96H585" fill="none" stroke="#cad5e2" />
      <text x="2" y="21">{{ bounds.max.toFixed(2) }}</text>
      <text x="2" y="96">{{ bounds.min.toFixed(2) }}</text>
      <text x="60" y="115">1</text>
      <text x="580" text-anchor="end" y="115">{{ bounds.count }} {{ unit }}</text>
      <svg :width="step == null ? 600 : x(step) + 1" height="110">
        <polyline
          v-for="(line, i) in lines"
          :key="i"
          :points="line"
          :stroke="palette[i]"
          stroke-width="2.5"
          fill="none"
        />
      </svg>
      <template v-if="step != null">
        <circle
          v-for="(s, i) in series"
          :key="i"
          :cx="x(step)"
          :cy="y(s.values[step])"
          r="4"
          :fill="palette[i]"
        />
      </template>
    </svg>
  </div>
</template>
<style scoped>
.plot {
  font-size: 13px;
  font-weight: 600;
  min-width: 0;
}
.plot > svg {
  width: 100%;
  display: block;
  max-height: 140px;
  fill: #52667b;
}
</style>
