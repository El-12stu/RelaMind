<template>
  <svg class="feature-doodle" viewBox="0 0 48 48" aria-hidden="true">
    <template v-if="kind === 'chat'">
      <path class="doodle-fill" d="M8 11.5c0-3 2.4-5.5 5.5-5.5h21c3 0 5.5 2.5 5.5 5.5v16c0 3-2.5 5.5-5.5 5.5H21l-8.4 7.2c-1 .8-2.6.1-2.6-1.2V32A5.5 5.5 0 0 1 8 27.5z" />
      <circle class="doodle-eye" cx="19" cy="21" r="1.6" />
      <circle class="doodle-eye" cx="29" cy="21" r="1.6" />
      <path class="doodle-line" d="M19.5 26c2.7 2.4 6.3 2.4 9 0" />
      <path class="doodle-spark" d="M36 5v5m-2.5-2.5h5" />
    </template>
    <template v-else-if="kind === 'diary'">
      <path class="doodle-fill" d="M13 7h22a3 3 0 0 1 3 3v29H16a5 5 0 0 1-5-5V10a3 3 0 0 1 2-3z" />
      <path class="doodle-line" d="M11 12h23M17 18h14M17 23h13M17 28h8" />
      <path class="doodle-ribbon" d="M31 7v8l-3-2-3 2V7" />
      <path class="doodle-spark" d="M8 31c1.8-1.6 3.6-1.6 5.4 0m17 7h.1" />
    </template>
    <template v-else-if="kind === 'review'">
      <path class="doodle-fill" d="M12 7h18l7 7v24H15a4 4 0 0 1-4-4V10a3 3 0 0 1 1-3z" />
      <path class="doodle-line" d="M29 8v7h7M16 20h12M16 25h10" />
      <circle class="doodle-review" cx="31.5" cy="31" r="6" />
      <path class="doodle-review-line" d="m36 35.5 4 4" />
    </template>
    <template v-else-if="kind === 'auto'">
      <circle class="doodle-sun" cx="24" cy="23" r="12" />
      <path class="doodle-line" d="M18.5 23.5c1.6-2.1 3.1-2.1 4.7 0m2.1 0c1.6-2.1 3.1-2.1 4.7 0M20 29c2.4 1.9 5.6 1.9 8 0" />
      <path class="doodle-spark" d="M24 3v4m17 16h-4M11 11l-3-3m28 0-3 3M7 23H3" />
      <path class="doodle-hill" d="M14 38c2.2-2 4.4-2 6.6 0s4.4 2 6.6 0 4.4-2 6.6 0" />
    </template>
    <template v-else>
      <rect class="doodle-frame" x="6.5" y="9" width="35" height="29" rx="5" />
      <circle class="doodle-sun" cx="32.5" cy="17" r="3.3" />
      <path class="doodle-hill" d="m10 33 9.2-9.3 6.2 5.4 5.5-4.8L38 32v3H10z" />
      <path class="doodle-line" d="M14 13h4" />
      <path class="doodle-spark" d="M38 5v3m-1.5-1.5h3" />
    </template>
  </svg>
</template>

<script setup>
defineProps({
  kind: { type: String, required: true }
})
</script>

<style scoped>
.feature-doodle {
  width: 42px;
  height: 42px;
  display: block;
  overflow: visible;
}

.doodle-fill {
  fill: #a8b4ff;
  stroke: #252f57;
  stroke-width: 1.6;
  stroke-linejoin: round;
}

.doodle-eye {
  fill: #26304f;
}

.doodle-line {
  fill: none;
  stroke: #e1e7ff;
  stroke-width: 1.7;
  stroke-linecap: round;
}

.doodle-spark {
  fill: none;
  stroke: #ffb58f;
  stroke-width: 1.8;
  stroke-linecap: round;
}

.doodle-ribbon {
  fill: #ffafaa;
  stroke: #9b566b;
  stroke-width: 1.2;
  stroke-linejoin: round;
}

.doodle-frame {
  fill: #fff0cb;
  stroke: #59618d;
  stroke-width: 1.7;
}

.doodle-sun {
  fill: #ffcd8c;
}

.doodle-hill {
  fill: #77ddc8;
  stroke: #4b6284;
  stroke-width: 1.4;
  stroke-linejoin: round;
}

.doodle-review {
  fill: #ffd1a2;
  stroke: #9b6475;
  stroke-width: 1.5;
}

.doodle-review-line {
  fill: none;
  stroke: #ffc08d;
  stroke-width: 2;
  stroke-linecap: round;
}
</style>
