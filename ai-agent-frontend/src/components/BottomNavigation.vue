<template>
  <nav class="bottom-navigation" aria-label="主要功能">
    <RouterLink
      v-for="item in items"
      :key="item.to"
      :to="item.to"
      :aria-label="item.label"
      :aria-current="isActive(item.to) ? 'page' : undefined"
      :class="{ active: isActive(item.to) }"
    >
      <FeatureDoodle class="nav-icon" :kind="item.kind" />
      <span>{{ item.label }}</span>
    </RouterLink>
  </nav>
</template>

<script setup>
import { useRoute } from 'vue-router'
import FeatureDoodle from './FeatureDoodle.vue'

const route = useRoute()
const items = [
  { to: '/relamind', label: '对话', kind: 'chat' },
  { to: '/diary', label: '日记', kind: 'diary' },
  { to: '/super-agent', label: '创作', kind: 'create' }
]

const isActive = path => route.path === path
</script>
