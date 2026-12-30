import { computed, onUnmounted, ref, shallowRef, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useServices } from './use-services.js'
import { useScenarioEditor } from './use-scenario-editor.js'
import { buildPlanRequest } from '../domain/plan/plan-request.js'

export function useAlgorithmReplay() {
  const services = useServices()
  const editor = useScenarioEditor()
  const mode = ref('dijkstra')
  const dataset = ref('class')
  const last = services.plan.lastScenario()
  const plan = shallowRef(null)
  const data = shallowRef(null)
  const busy = ref(false)
  const step = ref(0)
  const speed = ref(1)
  const playing = ref(false)
  const generations = ref(30)
  const iterations = ref(100)
  const start = ref('A')
  const end = ref('D')
  const sites = computed(() => plan.value?.nodes.map((n) => n.site_no) ?? ['A', 'B', 'C', 'D'])
  const frames = computed(() => data.value?.frames ?? [])
  const limit = computed(() => frames.value.length - 1)
  const frame = computed(() => frames.value[step.value])
  let timer
  let disposed = false

  function pause() {
    clearTimeout(timer)
    playing.value = false
  }
  function seek(index) {
    pause()
    step.value = index
  }
  function play() {
    pause()
    if (step.value >= limit.value) return
    playing.value = true
    timer = setTimeout(() => {
      step.value++
      play()
    }, 1100 / speed.value)
  }
  function clear() {
    seek(0)
    data.value = null
  }
  watch([mode, start, end, generations, iterations], clear, { flush: 'sync' })
  watch(dataset, async (source) => {
    clear()
    plan.value = null
    busy.value = true
    try {
      if (source === 'last') plan.value = last
      if (source === 'system') {
        const [centers, merchants, roads] = await Promise.all([
          services.centers.list(),
          services.merchants.list(),
          services.roads.list(),
        ])
        editor.applyReferenceData(centers, merchants, roads)
        plan.value = buildPlanRequest(editor.scenarioInput.value)
        if (sites.value.length < 2) throw Error('请先在配送规划中配置有效站点')
      }
      start.value = sites.value[0]
      end.value = sites.value.at(-1)
    } catch (error) {
      ElMessage.error(error.message)
      dataset.value = 'class'
    } finally {
      busy.value = false
    }
  })
  async function run() {
    if (busy.value) return
    clear()
    busy.value = true
    try {
      const result = await services.plan.analyze(mode.value, {
        plan: plan.value,
        start: start.value,
        end: end.value,
        generations: generations.value,
        iterations: iterations.value,
      })
      if (!disposed) data.value = result
    } catch (error) {
      if (!disposed) ElMessage.error(error.message)
    } finally {
      busy.value = false
    }
  }
  onUnmounted(() => {
    disposed = true
    pause()
  })
  return {
    mode,
    dataset,
    last,
    plan,
    data,
    busy,
    step,
    speed,
    playing,
    generations,
    iterations,
    start,
    end,
    sites,
    frames,
    limit,
    frame,
    pause,
    seek,
    play,
    run,
  }
}
