<template>
  <main class="page-shell home-page page-enter">
    <header class="page-topbar">
      <RouterLink class="brand-lockup" to="/" aria-label="RelaMind 首页">
        <div class="brand-name">RelaMind</div>
      </RouterLink>
      <span class="page-date">{{ todayLabel }}</span>
    </header>

    <section class="home-hero" aria-label="RelaMind">
      <div class="hero-mascot"><BrandMascot :size="112" /></div>
      <h1>把日子，收进来。</h1>
    </section>

    <section class="entry-grid" aria-label="主要功能">
      <button class="entry-card conversation-card" type="button" @click="navigate('/relamind')">
        <span class="entry-icon-wrap"><FeatureDoodle class="entry-icon" kind="chat" /></span>
        <span class="entry-title">对话</span>
        <span class="entry-arrow" aria-hidden="true">↗</span>
      </button>

      <button class="entry-card diary-card" type="button" @click="navigate('/diary')">
        <span class="entry-icon-wrap"><FeatureDoodle class="entry-icon" kind="diary" /></span>
        <span class="entry-title">日记</span>
        <span class="entry-arrow" aria-hidden="true">↗</span>
      </button>

      <button class="entry-card creation-card" type="button" @click="navigate('/super-agent')">
        <span class="entry-icon-wrap"><FeatureDoodle class="entry-icon" kind="create" /></span>
        <span class="entry-title">创作</span>
        <span class="entry-arrow" aria-hidden="true">↗</span>
      </button>
    </section>

    <BottomNavigation />
  </main>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useHead } from '@vueuse/head'
import BrandMascot from '../components/BrandMascot.vue'
import BottomNavigation from '../components/BottomNavigation.vue'
import FeatureDoodle from '../components/FeatureDoodle.vue'

useHead({
  title: 'RelaMind',
  meta: [{ name: 'description', content: '记录生活，回望自己的成长。' }]
})

const router = useRouter()
const todayLabel = computed(() => new Intl.DateTimeFormat('zh-CN', {
  month: 'long', day: 'numeric'
}).format(new Date()))
const navigate = path => router.push(path)
</script>

<style scoped>
.home-page {
  max-width: 1040px;
  display: flex;
  flex-direction: column;
}

.home-page .page-topbar {
  min-height: 88px;
}

.brand-name {
  font-size: 21px;
  letter-spacing: 0;
}

.home-hero {
  min-height: 260px;
  position: relative;
  display: grid;
  align-content: center;
  justify-items: center;
  gap: 0;
  margin: 0 0 28px;
  padding: 12px;
}

.hero-mascot {
  display: grid;
  place-items: center;
  width: 154px;
  height: 154px;
  border: 1px solid var(--line);
  border-radius: 38px 38px 38px 12px;
  background: var(--paper-light);
}

.hero-mascot :deep(.brand-mascot) {
  width: 112px;
  height: 112px;
  flex-basis: 112px;
  border: 0;
  border-radius: 28px 28px 28px 9px;
  background: transparent;
  box-shadow: none;
}

.hero-mascot :deep(.brand-mascot svg) {
  width: 104px;
  height: 104px;
}

.home-hero h1 {
  margin: 17px 0 0;
  color: var(--ink);
  font-size: 29px;
  font-weight: 650;
  letter-spacing: 0;
}

.entry-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 17px;
  padding-bottom: 12px;
}

.entry-card {
  min-height: 176px;
  position: relative;
  display: grid;
  grid-template-rows: 1fr auto;
  justify-items: center;
  align-items: center;
  gap: 11px;
  overflow: hidden;
  padding: 19px 18px 16px;
  border: 1px solid var(--line);
  border-radius: 8px;
  color: var(--ink);
  background: var(--paper-light);
  box-shadow: none;
  cursor: pointer;
  transition: border-color 160ms ease, background 160ms ease;
}

.entry-card::before {
  display: none;
}

.entry-card:hover,
.entry-card:focus-visible {
  border-color: var(--entry-accent);
  background: var(--paper-deep);
}

.conversation-card { --entry-accent: var(--lavender); }
.diary-card { --entry-accent: var(--moss); }
.creation-card { --entry-accent: var(--clay); }

.entry-icon-wrap {
  width: 104px;
  height: 104px;
  display: grid;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--paper-deep);
}

.entry-icon {
  width: 78px;
  height: 78px;
  padding: 3px;
}

.entry-title {
  font-size: 16px;
  font-weight: 650;
  letter-spacing: 0;
}

.entry-arrow {
  position: absolute;
  top: 17px;
  right: 18px;
  color: var(--ink-faint);
  font-size: 16px;
  transition: color 160ms ease;
}

.entry-card:hover .entry-arrow {
  color: var(--ink);
}

@media (max-width: 700px) {
  .home-page .page-topbar { min-height: 74px; }

  .home-hero {
    min-height: 230px;
    margin: 0 0 19px;
  }

  .hero-mascot { width: 134px; height: 134px; border-radius: 32px 32px 32px 10px; }
  .hero-mascot :deep(.brand-mascot) { width: 104px; height: 104px; flex-basis: 104px; }
  .hero-mascot :deep(.brand-mascot svg) { width: 98px; height: 98px; }
  .home-hero h1 { font-size: 26px; }

  .entry-grid {
    grid-template-columns: 1fr;
    gap: 10px;
  }

  .entry-card {
    min-height: 82px;
    grid-template-columns: 64px 1fr auto;
    grid-template-rows: 1fr;
    justify-items: start;
    gap: 13px;
    padding: 9px 12px;
    border-radius: 8px;
  }

  .entry-card::before {
    display: none;
  }

  .entry-icon-wrap {
    width: 60px;
    height: 60px;
    border-radius: 8px;
  }

  .entry-icon { width: 52px; height: 52px; }
  .entry-title { align-self: center; font-size: 16px; }
  .entry-arrow { position: static; margin-right: 4px; font-size: 18px; }
}
</style>
