<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  listSlotCatalog,
  pageMyAds,
  savePlacement,
  type AdTarget,
  type MyAdRow,
  type SlotOption
} from '../../api/advertiser'
import { statusText } from '../../utils/adStatus'
import { usePlacement } from '../../composables/usePlacement'

const route = useRoute()
const adId = ref<number>(Number(route.query.adId ?? 0))
const myAds = ref<MyAdRow[]>([])

const categoryIdsText = ref('')
const keywordsText = ref('')
const regionsText = ref('')
const hoursText = ref('')

const placement = usePlacement({
  listSlots: listSlotCatalog,
  savePlacement,
  notify: (type, message) => {
    if (type === 'error') {
      ElMessage.error(message)
    } else if (type === 'warning') {
      ElMessage.warning(message)
    } else {
      ElMessage.success(message)
    }
  }
})

/** 按站点分组：每组用 radio 表达「每站至多 1 位」的硬约束。 */
const grouped = computed(() => {
  const map = new Map<string, SlotOption[]>()
  for (const slot of placement.slots.value) {
    const list = map.get(slot.siteCode) ?? []
    list.push(slot)
    map.set(slot.siteCode, list)
  }
  return [...map.entries()].map(([siteCode, slots]) => ({ siteCode, slots }))
})

const selectedAd = computed(() => myAds.value.find((ad) => ad.adId === adId.value))

function selectedOfSite(siteCode: string): string {
  return placement.selectedCodes.value.find((code) => placement.siteOf(code) === siteCode) ?? ''
}

function pick(siteCode: string, slotCode: string): void {
  if (!slotCode || selectedOfSite(siteCode) === slotCode) {
    return
  }
  placement.toggle(slotCode)
}

function nums(text: string): number[] {
  return text
    .split(/[,，\s]+/)
    .map((item) => Number(item.trim()))
    .filter((value) => Number.isFinite(value) && value > 0)
}

function words(text: string): string[] {
  return text
    .split(/[,，\s]+/)
    .map((item) => item.trim())
    .filter((item) => item.length > 0)
}

async function load(): Promise<void> {
  const data = await pageMyAds(undefined, 1, 100)
  myAds.value = data.records
  if (!adId.value && myAds.value.length > 0) {
    adId.value = myAds.value[0].adId
  }
  await placement.load(selectedAd.value?.slotCodes ?? [])
}

async function save(): Promise<void> {
  if (!adId.value) {
    ElMessage.warning('先选一条广告')
    return
  }
  const target: AdTarget = {
    categoryIds: nums(categoryIdsText.value),
    keywords: words(keywordsText.value),
    regions: words(regionsText.value),
    hours: nums(hoursText.value)
  }
  await placement.save(adId.value, target)
}

onMounted(load)
</script>

<template>
  <div class="pc-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">投放配置</h1>
        <p class="page-sub">投放应答规则（投哪些位 + 投给谁）</p>
      </div>
    </div>

    <el-card class="panel-card" shadow="never">
      <el-form label-width="110px" size="small" class="placement-form">
        <el-form-item label="广告">
          <el-select v-model="adId" style="width: 320px" @change="load">
            <el-option v-for="ad in myAds" :key="ad.adId" :label="`#${ad.adId} ${ad.title}`" :value="ad.adId" />
          </el-select>
          <span v-if="selectedAd" class="muted">当前状态：{{ statusText(selectedAd.status) }}</span>
        </el-form-item>

        <el-form-item label="投放范围">
          <el-radio-group
            :model-value="placement.autoMode.value"
            @change="(value: string | number | boolean | undefined) => placement.setAutoMode(value === true)"
          >
            <el-radio :value="true">自动分配（任意站点任意广告位）</el-radio>
            <el-radio :value="false">手工指定广告位（高级）</el-radio>
          </el-radio-group>
          <span v-if="placement.autoMode.value" class="muted">
            不选投放位 = 任意站点任意广告位，由平台在媒体站请求时现场分配；
            同一条广告在同一个站点最多只占一个广告位
          </span>
          <span v-else class="muted">手工配置按人工配置投，不参与自动分配；每站最多 1 个位</span>
        </el-form-item>

        <el-form-item v-if="!placement.autoMode.value" label="投放位置">
          <div class="sites">
            <div v-for="group in grouped" :key="group.siteCode" class="site-block">
              <div class="site-title">{{ group.siteCode }}（每站最多 1 个位）</div>
              <el-radio-group
                :model-value="selectedOfSite(group.siteCode)"
                @change="(value: string | number | boolean | undefined) => pick(group.siteCode, String(value ?? ''))"
              >
                <el-radio v-for="slot in group.slots" :key="slot.slotCode" :value="slot.slotCode">
                  {{ slot.slotName }}（{{ slot.slotCode }}，容量 {{ slot.capacity }}）
                </el-radio>
              </el-radio-group>
            </div>
            <el-empty v-if="grouped.length === 0" description="还没有开放的广告位" />
          </div>
        </el-form-item>

        <el-form-item label="类目 ID">
          <el-input v-model="categoryIdsText" placeholder="多个用逗号分隔，留空表示不限" />
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="keywordsText" placeholder="多个用逗号分隔，留空表示不限" />
        </el-form-item>
        <el-form-item label="地域">
          <el-input v-model="regionsText" placeholder="如 上海,北京，留空表示不限" />
        </el-form-item>
        <el-form-item label="时段">
          <el-input v-model="hoursText" placeholder="0-23，多个用逗号分隔，留空表示全天" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="placement.saving.value" @click="save">保存投放规则</el-button>
          <span class="muted">保存后立即生效，不需要重新审核</span>
        </el-form-item>
      </el-form>

      <el-alert v-if="placement.error.value" :title="placement.error.value" type="error" :closable="false" show-icon />
    </el-card>
  </div>
</template>

<style scoped>
.placement-form :deep(.el-form-item) { margin-bottom: 18px; }
.placement-form :deep(.el-form-item:last-child) { margin-bottom: 4px; }
.placement-form :deep(.el-select) { max-width: 100%; }
.sites {
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 100%;
}
.site-block {
  padding: 10px 14px;
  border: 1px solid var(--pt-border-light);
  border-radius: 10px;
  background: #f9fafc;
}
.site-title {
  margin-bottom: 6px;
  color: var(--pt-text);
  font-size: 13px;
  font-weight: 600;
}
.site-block :deep(.el-radio-group) {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 18px;
}
.muted {
  margin-left: 8px;
  color: var(--pt-text-3);
  font-size: 12px;
  line-height: 1.6;
}
@media (max-width: 767px) {
  .placement-form :deep(.el-form-item) { display: block; }
  .placement-form :deep(.el-form-item__label) {
    width: auto !important;
    padding-bottom: 4px;
    justify-content: flex-start;
    text-align: left;
  }
  .placement-form :deep(.el-form-item__content) {
    margin-left: 0 !important;
    display: block;
  }
  .placement-form :deep(.el-select) { width: 100% !important; }
  .muted { display: block; margin-left: 0; margin-top: 4px; }
}
</style>
