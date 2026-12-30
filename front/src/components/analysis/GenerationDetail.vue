<script setup>
import { computed, ref, watch } from 'vue'
const props = defineProps({ frame: Object, genes: Array })
const selected = ref(0)
watch(
  () => props.frame,
  (f) => {
    selected.value = Math.max(
      0,
      f.children.findIndex((c) => c.swap),
    )
  },
  { immediate: true },
)
const child = computed(() => props.frame.children[selected.value])
const rows = computed(() => {
  const { first, second, child: id, swap } = child.value
  const crossed = [...props.genes[id]]
  if (swap) {
    const [a, b] = swap
    ;[crossed[a], crossed[b]] = [crossed[b], crossed[a]]
  }
  return { 父代一: props.genes[first], 父代二: props.genes[second], 交叉后: crossed, 子代: props.genes[id] }
})
const hue = (gene) => Array.from(gene).reduce((v, c) => v * 31 + c.charCodeAt(0) * 59, 0) % 360
</script>
<template>
  <div class="row">
    种群 {{ frame.population.length }} · 精英 {{ frame.elite }}
    <el-select v-model="selected" style="width: 150px" size="small">
      <el-option
        v-for="(c, i) in frame.children"
        :key="i"
        :value="i"
        :label="'子代 ' + (i + 1) + (c.swap ? ' · 有变异' : ' · 无变异')"
      />
    </el-select>
  </div>
  <div class="genes">
    <div v-for="(order, name) in rows" :key="name">
      <span>{{ name }}</span>
      <b
        v-for="(g, i) in order"
        :key="g"
        :style="{ background: 'hsl(' + hue(g) + ' 76% 90%)' }"
        :class="{
          inherited: name !== '父代二' && i >= child.a && i <= child.b,
          changed: name === '子代' && child.swap?.includes(i),
        }"
        >{{ g }}</b
      >
    </div>
  </div>
  <small
    >蓝线继承第 {{ child.a + 1 }}–{{ child.b + 1 }} 位，按父代二补齐。{{
      child.swap ? '红框交换第 ' + child.swap.map((i) => i + 1).join('、') + ' 位' : '未变异'
    }}</small
  >
  <div class="population">
    <table>
      <tbody>
        <tr v-for="([id, cost], i) in frame.population" :key="i">
          <td>{{ i < frame.elite ? '精英' : '个体' }} {{ i + 1 }}</td>
          <td>{{ genes[id].join(' ') }}</td>
          <td>{{ cost.toFixed(2) }}</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
<style scoped>
.genes,
.population {
  overflow: auto;
  margin: 8px 0;
}
.genes div {
  white-space: nowrap;
}
span {
  display: inline-block;
  width: 48px;
}
b {
  display: inline-block;
  padding: 3px 5px;
  margin: 2px;
  border-bottom: 3px solid transparent;
  border-radius: 3px;
}
.inherited {
  border-color: #2678df;
}
.changed {
  outline: 2px solid #df4945;
}
.population {
  max-height: 105px;
  white-space: nowrap;
}
</style>
