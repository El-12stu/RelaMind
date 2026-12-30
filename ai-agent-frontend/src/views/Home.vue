<template>
  <main class="page-shell home-page page-enter">
    <header class="page-topbar">
      <RouterLink class="brand-lockup" to="/" aria-label="RelaMind 首页">
        <BrandMascot />
        <div class="brand-name">RelaMind</div>
      </RouterLink>
      <span class="page-date">{{ todayLabel }}</span>
    </header>

    <section class="home-hero" aria-label="RelaMind">
      <div class="hero-orbit orbit-one"></div>
      <div class="hero-orbit orbit-two"></div>
      <span class="hero-star star-one" aria-hidden="true">✦</span>
      <span class="hero-star star-two" aria-hidden="true">✧</span>
      <span class="hero-star star-three" aria-hidden="true">✦</span>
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
  min-height: 92px;
}

.brand-name {
  font-size: 20px;
  letter-spacing: 0.01em;
}

.home-hero {
  min-height: 310px;
  position: relative;
  display: grid;
  align-content: center;
  justify-items: center;
  overflow: hidden;
  isolation: isolate;
  margin: 8px 0 28px;
  border: 1px solid rgba(171, 158, 255, 0.13);
  border-radius: 34px;
  background:
    radial-gradient(ellipse at 50% 68%, rgba(97, 73, 182, 0.24), transparent 43%),
    radial-gradient(ellipse at 50% 5%, rgba(25, 177, 193, 0.12), transparent 42%),
    linear-gradient(140deg, rgba(18, 22, 42, 0.98), rgba(12, 15, 30, 0.96));
  box-shadow: 0 28px 90px rgba(0, 0, 0, 0.25), inset 0 1px rgba(255, 255, 255, 0.035);
}

.home-hero::before,
.home-hero::after {
  position: absolute;
  z-index: -1;
  width: 330px;
  height: 330px;
  border: 1px solid rgba(156, 147, 255, 0.11);
  border-radius: 50%;
  content: '';
}

.home-hero::after {
  width: 244px;
  height: 244px;
  border-color: rgba(103, 226, 212, 0.09);
}

.hero-mascot {
  z-index: 1;
  display: grid;
  place-items: center;
  width: 154px;
  height: 154px;
  border: 1px solid rgba(194, 183, 255, 0.2);
  border-radius: 50%;
  background: radial-gradient(circle, rgba(95, 75, 160, 0.24), rgba(32, 37, 67, 0.1) 70%);
  box-shadow: 0 0 60px rgba(111, 93, 219, 0.24), inset 0 0 30px rgba(150, 138, 255, 0.08);
  animation: mascot-hover 5s ease-in-out infinite;
}

.hero-mascot :deep(.brand-mascot) {
  width: 112px;
  height: 112px;
  flex-basis: 112px;
  border-radius: 34px 34px 34px 13px;
}

.hero-mascot :deep(.brand-mascot svg) {
  width: 104px;
  height: 104px;
}

.home-hero h1 {
  z-index: 1;
  margin: 19px 0 0;
  color: var(--ink);
  font-family: 'Playfair Display', 'Songti SC', Georgia, serif;
  font-size: clamp(25px, 4vw, 32px);
  font-weight: 500;
  letter-spacing: 0.04em;
}

.hero-orbit {
  position: absolute;
  width: 410px;
  height: 110px;
  border: 1px solid rgba(134, 147, 255, 0.21);
  border-radius: 50%;
  transform: rotate(-21deg);
  animation: orbit-drift 18s linear infinite;
}

.orbit-two {
  width: 355px;
  height: 90px;
  border-color: rgba(98, 229, 217, 0.14);
  transform: rotate(27deg);
  animation-direction: reverse;
  animation-duration: 24s;
}

.hero-star {
  position: absolute;
  z-index: 1;
  color: #b9afff;
  text-shadow: 0 0 14px rgba(184, 171, 255, 0.7);
  animation: star-pulse 2.8s ease-in-out infinite;
}

.star-one { top: 20%; left: 24%; font-size: 16px; }
.star-two { top: 34%; right: 24%; color: #7ce4d6; font-size: 23px; animation-delay: -1s; }
.star-three { bottom: 21%; left: 31%; color: #f1a2c9; font-size: 11px; animation-delay: -1.8s; }

.entry-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 17px;
  padding-bottom: 12px;
}

.entry-card {
  min-height: 190px;
  position: relative;
  display: grid;
  grid-template-rows: 1fr auto;
  justify-items: center;
  align-items: center;
  gap: 11px;
  overflow: hidden;
  padding: 20px 18px 17px;
  border: 1px solid rgba(176, 183, 255, 0.13);
  border-radius: 26px;
  color: var(--ink);
  background: linear-gradient(145deg, rgba(23, 28, 49, 0.88), rgba(15, 19, 35, 0.91));
  box-shadow: 0 14px 32px rgba(0, 0, 0, 0.17), inset 0 1px rgba(255, 255, 255, 0.04);
  cursor: pointer;
  transition: transform 220ms cubic-bezier(.2,.8,.2,1), border-color 220ms ease, box-shadow 220ms ease, background 220ms ease;
}

.entry-card::before {
  position: absolute;
  inset: auto 16% 29% 16%;
  height: 70px;
  border-radius: 50%;
  background: var(--entry-glow);
  filter: blur(28px);
  opacity: 0.34;
  content: '';
  transition: opacity 220ms ease, transform 220ms ease;
}

.entry-card:hover,
.entry-card:focus-visible {
  transform: translateY(-5px);
  border-color: var(--entry-line);
  box-shadow: 0 19px 40px rgba(0, 0, 0, 0.27), 0 0 35px var(--entry-glow);
}

.entry-card:hover::before,
.entry-card:focus-visible::before {
  opacity: 0.65;
  transform: scale(1.2);
}

.conversation-card { --entry-glow: rgba(119, 154, 255, 0.45); --entry-line: rgba(141, 168, 255, 0.42); }
.diary-card { --entry-glow: rgba(117, 222, 199, 0.4); --entry-line: rgba(117, 222, 199, 0.4); }
.creation-card { --entry-glow: rgba(235, 146, 206, 0.39); --entry-line: rgba(235, 146, 206, 0.4); }

.entry-icon-wrap {
  z-index: 1;
  width: 112px;
  height: 112px;
  display: grid;
  place-items: center;
  border: 1px solid var(--entry-line);
  border-radius: 34px;
  background: radial-gradient(circle at 32% 25%, rgba(255, 255, 255, 0.12), rgba(255, 255, 255, 0.025) 68%);
  box-shadow: 0 0 28px var(--entry-glow), inset 0 1px rgba(255, 255, 255, 0.12);
}

.entry-icon {
  width: 83px;
  height: 83px;
  padding: 5px;
  animation: icon-float 4.1s ease-in-out infinite;
}

.diary-card .entry-icon { animation-delay: -1.3s; }
.creation-card .entry-icon { animation-delay: -2.7s; }

.entry-title {
  z-index: 1;
  font-size: 16px;
  font-weight: 650;
  letter-spacing: 0.1em;
}

.entry-arrow {
  position: absolute;
  top: 17px;
  right: 18px;
  color: rgba(229, 232, 255, 0.55);
  font-size: 16px;
  transition: transform 200ms ease, color 200ms ease;
}

.entry-card:hover .entry-arrow {
  color: var(--ink);
  transform: translate(2px, -2px);
}

@keyframes mascot-hover {
  0%, 100% { transform: translateY(0) rotate(-1deg); }
  50% { transform: translateY(-7px) rotate(1deg); }
}

@keyframes icon-float {
  0%, 100% { transform: translateY(0) rotate(-1deg); }
  50% { transform: translateY(-5px) rotate(1deg); }
}

@keyframes orbit-drift {
  from { transform: rotate(-21deg); }
  to { transform: rotate(339deg); }
}

@keyframes star-pulse {
  0%, 100% { opacity: 0.55; transform: scale(0.9); }
  50% { opacity: 1; transform: scale(1.12); }
}

@media (max-width: 700px) {
  .home-page .page-topbar { min-height: 74px; }

  .home-hero {
    min-height: 250px;
    margin: 8px 0 19px;
    border-radius: 29px;
  }

  .hero-mascot { width: 132px; height: 132px; }
  .hero-mascot :deep(.brand-mascot) { width: 96px; height: 96px; flex-basis: 96px; border-radius: 29px 29px 29px 11px; }
  .hero-mascot :deep(.brand-mascot svg) { width: 90px; height: 90px; }
  .hero-orbit { width: 335px; height: 90px; }
  .orbit-two { width: 286px; height: 75px; }
  .star-one { left: 15%; }
  .star-two { right: 14%; }
  .star-three { left: 20%; }

  .entry-grid {
    grid-template-columns: 1fr;
    gap: 10px;
  }

  .entry-card {
    min-height: 102px;
    grid-template-columns: 90px 1fr auto;
    grid-template-rows: 1fr;
    justify-items: start;
    gap: 15px;
    padding: 11px 18px;
    border-radius: 22px;
  }

  .entry-card::before {
    inset: 14% auto 14% 4%;
    width: 90px;
    height: auto;
  }

  .entry-icon-wrap {
    width: 78px;
    height: 78px;
    border-radius: 25px;
  }

  .entry-icon { width: 61px; height: 61px; }
  .entry-title { align-self: center; font-size: 17px; }
  .entry-arrow { position: static; margin-right: 4px; font-size: 19px; }
}

@media (prefers-reduced-motion: reduce) {
  .hero-mascot,
  .hero-orbit,
  .hero-star,
  .entry-icon {
    animation: none;
  }
}
</style>
