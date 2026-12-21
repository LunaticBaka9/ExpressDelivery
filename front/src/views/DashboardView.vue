<!--
  模块职责：运营概览页——展示基础数据统计、高优先级商家、库存预警与系统能力入口。
  数据链路：
    services（注入）-> useReferenceData（并行加载）-> summarizeDashboard（纯函数派生）-> 本页面展示。
  说明：页面只负责布局与交互跳转，不内嵌统计公式或接口地址。
-->
<script setup>
import {computed, onMounted} from 'vue'
import {useRouter} from 'vue-router'
import {useServices} from '../composables/use-services.js'
import {useAuth} from '../composables/use-auth.js'
import {useReferenceData} from '../composables/use-reference-data.js'
import {summarizeDashboard} from '../domain/dashboard/dashboard-summary.js'
import {CAPABILITIES} from '../features/dashboard/capabilities.js'
import {MERCHANT_STATUS_TAG_MAP, PRIORITY_TAG_MAP} from '../features/shared/enums.js'
import StatCard from '../components/common/StatCard.vue'

const services = useServices()
const router = useRouter()
const {role} = useAuth()
const isAdmin = computed(() => role.value === 'ADMIN')
const canPlan = computed(() => ['ADMIN', 'COURIER'].includes(role.value))
const canManageMerchants = computed(() => ['ADMIN', 'MERCHANT'].includes(role.value))

const {
    centers,
    merchants,
    products,
    loading: referenceLoading,
    error: referenceError,
    load: loadReference,
} = useReferenceData({
    centersApi: services.centers,
    merchantsApi: services.merchants,
    productsApi: services.products,
})

const summary = computed(() =>
    summarizeDashboard({
        centers: centers.value,
        merchants: merchants.value,
        products: products.value,
    }),
)

onMounted(loadReference)
</script>

<template>
    <div class="page-stack">
        <el-alert
            v-if="referenceError"
            type="error"
            show-icon
            :closable="false"
            :title="referenceError.message"
            description="数据加载失败，请确认后台服务已正常启动后重试。"
        />

        <div class="stat-grid">
            <StatCard
                label="配送中心"
                :value="summary.centers.total"
                :hint="`${summary.centers.active} 个运营中`"
                icon="OfficeBuilding"
                tone="blue"
                :loading="referenceLoading"
            />
            <StatCard
                label="合作商家"
                :value="summary.merchants.total"
                :hint="`${summary.merchants.active} 家营业 · ${summary.merchants.vip} 家 VIP`"
                icon="Shop"
                tone="green"
                :loading="referenceLoading"
            />
            <StatCard
                label="在库商品"
                :value="summary.products.total"
                :hint="`${summary.products.onSale} 件在售 · 总库存 ${summary.products.totalStock}`"
                icon="Goods"
                tone="orange"
                :loading="referenceLoading"
            />
            <StatCard
                label="库存预警"
                :value="summary.products.lowStock"
                :hint="`库存低于 ${summary.lowStockThreshold} 件的商品`"
                icon="Warning"
                tone="red"
                :loading="referenceLoading"
            />
        </div>

        <el-row :gutter="16">
            <el-col :xs="24" :lg="15">
                <el-card shadow="never" class="panel-card panel-card--fill">
                    <template #header>
                        <div class="card-header">
                            <span>高优先级商家</span>
                            <el-tag type="danger" effect="light" size="small">VIP 优先配送</el-tag>
                        </div>
                    </template>
                    <el-table :data="summary.priorityMerchants" size="small" style="width: 100%">
                        <el-table-column prop="name" label="商家" min-width="140"/>
                        <el-table-column prop="address" label="地址" min-width="180" show-overflow-tooltip/>
                        <el-table-column label="优先级" width="90">
                            <template #default="{ row }">
                                <el-tag
                                    :type="PRIORITY_TAG_MAP[row.priorityLevel]?.type || 'info'"
                                    size="small"
                                    effect="light"
                                >
                                    {{ PRIORITY_TAG_MAP[row.priorityLevel]?.text || '普通' }}
                                </el-tag>
                            </template>
                        </el-table-column>
                        <el-table-column label="状态" width="90">
                            <template #default="{ row }">
                                <el-tag
                                    :type="MERCHANT_STATUS_TAG_MAP[row.status]?.type || 'info'"
                                    size="small"
                                    effect="light"
                                >
                                    {{ MERCHANT_STATUS_TAG_MAP[row.status]?.text || '未知' }}
                                </el-tag>
                            </template>
                        </el-table-column>
                        <template #empty>
                            <el-empty description="暂无商家数据" :image-size="80"/>
                        </template>
                    </el-table>
                </el-card>
            </el-col>

            <el-col :xs="24" :lg="9">
                <el-card shadow="never" class="panel-card panel-card--fill">
                    <template #header>
                        <div class="card-header">
                            <span>库存预警</span>
                            <el-button
                                v-if="canManageMerchants"
                                link
                                type="primary"
                                @click="router.push('/products')"
                            >
                                去补货
                            </el-button>
                        </div>
                    </template>
                    <div v-if="summary.lowStockProducts.length" class="low-stock-list">
                        <div v-for="product in summary.lowStockProducts" :key="product.id" class="low-stock-item">
                            <div class="low-stock-item__main">
                                <span class="low-stock-item__name">{{ product.name }}</span>
                                <span class="low-stock-item__category">{{ product.category || '未分类' }}</span>
                            </div>
                            <el-tag type="danger" effect="light" size="small">剩余 {{ product.stock }} 件</el-tag>
                        </div>
                    </div>
                    <el-empty v-else description="库存充足，暂无预警" :image-size="80"/>
                </el-card>
            </el-col>
        </el-row>

        <el-card shadow="never" class="panel-card">
            <template #header>
                <div class="card-header">
                    <span>快速开始</span>
                    <span class="card-header__hint">常用调度与基础数据入口</span>
                </div>
            </template>

            <div class="quick-actions">
                <el-button type="primary" size="large" @click="router.push('/waybills')">
                    管理运单
                </el-button>
                <el-button v-if="canPlan" type="primary" size="large" @click="router.push('/plan')">
                    运行配送规划
                </el-button>
                <el-button v-if="isAdmin" size="large" @click="router.push('/centers')">维护配送中心</el-button>
                <el-button v-if="canManageMerchants" size="large" @click="router.push('/merchants')">维护商家</el-button>
                <el-button v-if="canManageMerchants" size="large" @click="router.push('/products')">维护商品</el-button>
                <el-button v-if="isAdmin" size="large" @click="router.push('/users')">管理用户</el-button>
            </div>

            <div class="capability-grid">
                <div
                    v-for="capability in CAPABILITIES"
                    :key="capability.key"
                    class="capability-card"
                    :class="`capability-card--${capability.tone}`"
                >
                    <div class="capability-card__head">
                        <el-icon :size="20">
                            <component :is="capability.icon"/>
                        </el-icon>
                        <strong>{{ capability.title }}</strong>
                    </div>
                    <p>{{ capability.description }}</p>
                </div>
            </div>
        </el-card>
    </div>
</template>

<style scoped>
.card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    font-weight: 600;
}

.card-header__hint {
    font-size: 12px;
    font-weight: 400;
    color: var(--app-text-tertiary);
}

.low-stock-list {
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.low-stock-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 10px 12px;
    border-radius: 0px;
    background: #fafbfd;
    border: 1px solid var(--app-border);
}

.low-stock-item__main {
    display: flex;
    flex-direction: column;
    min-width: 0;
}

.low-stock-item__name {
    font-size: 14px;
    font-weight: 500;
    color: var(--app-text-primary);
}

.low-stock-item__category {
    font-size: 12px;
    color: var(--app-text-tertiary);
}

.quick-actions {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    margin-bottom: 18px;
}

.capability-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
    gap: 12px;
}

.capability-card {
    padding: 14px 16px;
    border-radius: 0px;
    border: 1px solid var(--app-border);
    background: #fbfcfe;
}

.capability-card__head {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 6px;
    color: var(--app-text-primary);
}

.capability-card p {
    margin: 0;
    font-size: 12.5px;
    line-height: 1.6;
    color: var(--app-text-secondary);
}

.capability-card--blue .capability-card__head {
    color: #2563eb;
}

.capability-card--green .capability-card__head {
    color: #059669;
}

.capability-card--orange .capability-card__head {
    color: #d97706;
}

.capability-card--purple .capability-card__head {
    color: #7c3aed;
}

.capability-card--red .capability-card__head {
    color: #dc2626;
}
</style>
