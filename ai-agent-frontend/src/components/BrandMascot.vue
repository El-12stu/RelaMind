<template>
  <span class="brand-mascot" :style="{ '--mascot-size': `${size}px` }" aria-hidden="true">
    <svg viewBox="0 0 48 48" role="presentation">
      <path class="mascot-leaf" d="M26.6 11.9c.3-5.2 4.6-8.3 10.7-8.5-.2 6.2-3.3 10.4-8.6 10.7" />
      <path class="mascot-stem" d="M28.2 13.6c2.3-2.4 4.5-4 7-5.3" />
      <path class="mascot-body" d="M11.4 25.5c0-7.1 5.4-12.2 12.6-12.2s12.6 5.1 12.6 12.2v5.8c0 6.3-5.3 10.5-12.6 10.5s-12.6-4.2-12.6-10.5z" />
      <path class="mascot-ear" d="M12.4 22.2c-2.7-.7-4.4.9-4.2 3.1.2 1.8 1.8 3.1 4.1 3.1m23.4-6.2c2.7-.7 4.4.9 4.2 3.1-.2 1.8-1.8 3.1-4.1 3.1" />
      <circle class="mascot-eye" cx="19.3" cy="27.3" r="1.2" />
      <circle class="mascot-eye" cx="28.7" cy="27.3" r="1.2" />
      <path class="mascot-cheek" d="M15.6 31.1c1.7-1.5 3.5-1.5 5.2 0m6.4 0c1.7-1.5 3.5-1.5 5.2 0" />
      <path class="mascot-smile" d="M21 32.4c.8 1.5 1.8 2.2 3 2.2s2.2-.7 3-2.2" />
      <path class="mascot-sprout" d="M22.7 38.5c-2.2 1.9-4.4 2.5-6.3 1.8m8.9-1.8c2.2 1.9 4.4 2.5 6.3 1.8" />
    </svg>
  </span>
</template>

<script setup>
defineProps({
  size: { type: Number, default: 50 }
})
</script>

<style scoped>
.brand-mascot {
  width: var(--mascot-size);
  height: var(--mascot-size);
  flex: 0 0 var(--mascot-size);
  display: grid;
  place-items: center;
  overflow: hidden;
  border: 1px solid rgba(172, 164, 255, 0.3);
  border-radius: 18px 18px 18px 7px;
  background: linear-gradient(145deg, rgba(57, 63, 103, 0.96), rgba(26, 32, 57, 0.96));
  box-shadow: 0 6px 22px rgba(109, 93, 213, 0.23), inset 0 1px rgba(255, 255, 255, 0.13);
  transition: transform 180ms ease;
  animation: mascot-bob 4.5s ease-in-out infinite;
}

.brand-mascot svg {
  width: calc(var(--mascot-size) - 5px);
  height: calc(var(--mascot-size) - 5px);
  overflow: visible;
}

.mascot-body {
  fill: #fff1d8;
  stroke: #263851;
  stroke-width: 1.55;
}

.mascot-ear {
  fill: #f4a991;
  stroke: #263851;
  stroke-width: 1.45;
  stroke-linecap: round;
}

.mascot-leaf {
  fill: #78e0c3;
  stroke: #263851;
  stroke-width: 1.25;
  stroke-linejoin: round;
  transform-origin: 31px 14px;
  animation: leaf-sway 3.6s ease-in-out infinite;
}

.mascot-stem,
.mascot-smile,
.mascot-sprout {
  fill: none;
  stroke: #263851;
  stroke-width: 1.45;
  stroke-linecap: round;
}

.mascot-eye {
  fill: #263851;
}

.mascot-cheek {
  fill: none;
  stroke: #ed8e9f;
  stroke-width: 2.1;
  stroke-linecap: round;
}

@keyframes leaf-sway {
  0%, 100% { transform: rotate(0deg); }
  50% { transform: rotate(4deg); }
}

@keyframes mascot-bob {
  0%, 100% { transform: translateY(0) rotate(0deg); }
  50% { transform: translateY(-2px) rotate(-1deg); }
}

@media (max-width: 700px) {
  .brand-mascot {
    --mascot-size: 46px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .brand-mascot,
  .mascot-leaf {
    animation: none;
  }
}
</style>
