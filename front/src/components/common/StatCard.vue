<!--
  模块职责：通用指标卡片（仪表盘与规划结果复用），只负责展示，不包含数据获取。
  使用方式：
    <StatCard label="配送中心" :value="12" hint="8 个运营中" icon="OfficeBuilding" tone="blue" />
  说明：icon 传入 @element-plus/icons-vue 的全局组件名（组合根统一注册）。
-->
<script setup>
defineProps({
    /** 指标名称 */
    label: {type: String, required: true},
    /** 指标主值 */
    value: {type: [String, Number], default: '-'},
    /** 辅助说明 */
    hint: {type: String, default: ''},
    /** Element Plus 图标组件名 */
    icon: {type: String, default: 'DataLine'},
    /** 配色主题：blue / green / orange / purple / red */
    tone: {type: String, default: 'blue'},
    /** 是否展示骨架屏 */
    loading: {type: Boolean, default: false},
})
</script>

<template>
    <div class="stat-card" :class="`stat-card--${tone}`">
        <div class="stat-card__icon">
            <el-icon :size="22">
                <component :is="icon"/>
            </el-icon>
        </div>
        <div class="stat-card__body">
            <span class="stat-card__label">{{ label }}</span>
            <el-skeleton v-if="loading" :rows="0" animated style="width: 60%"/>
            <strong v-else class="stat-card__value">{{ value }}</strong>
            <span v-if="hint" class="stat-card__hint">{{ hint }}</span>
        </div>
    </div>
</template>

<style scoped>
.stat-card {
    display: flex;
    gap: 14px;
    padding: 20px;
    border-radius: 0px;
    background: #fff;
    border: 1px solid var(--app-border);
    box-shadow: var(--app-shadow);
}

.stat-card__icon {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 46px;
    height: 46px;
    border-radius: 0px;
    flex: none;
    color: #fff;
}

.stat-card--blue .stat-card__icon {
    background: linear-gradient(135deg, #3b82f6, #60a5fa);
}

.stat-card--green .stat-card__icon {
    background: linear-gradient(135deg, #10b981, #34d399);
}

.stat-card--orange .stat-card__icon {
    background: linear-gradient(135deg, #f59e0b, #fbbf24);
}

.stat-card--purple .stat-card__icon {
    background: linear-gradient(135deg, #8b5cf6, #a78bfa);
}

.stat-card--red .stat-card__icon {
    background: linear-gradient(135deg, #ef4444, #f87171);
}

.stat-card__body {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
}

.stat-card__label {
    font-size: 13px;
    color: var(--app-text-secondary);
}

.stat-card__value {
    font-size: 22px;
    line-height: 1.2;
    color: var(--app-text-primary);
    font-weight: 600;
}

.stat-card__hint {
    font-size: 12px;
    color: var(--app-text-tertiary);
}
</style>
