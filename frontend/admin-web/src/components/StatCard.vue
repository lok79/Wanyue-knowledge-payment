<script setup>
defineProps({
  title: { type: String, required: true },
  value: { type: [String, Number], required: true },
  tone: { type: String, default: 'teal' },
})
</script>

<template>
  <section class="stat-card wy-card" :class="`stat-card--${tone}`">
    <span>{{ title }}</span>
    <strong>{{ value }}</strong>
  </section>
</template>

<style scoped>
.stat-card {
  padding: 18px;
  border-radius: 18px;
  position: relative;
  overflow: hidden;
}

.stat-card::after {
  content: '';
  position: absolute;
  inset: auto -16px -16px auto;
  width: 90px;
  height: 90px;
  border-radius: 24px;
  opacity: 0.12;
  transform: rotate(18deg);
}

.stat-card span {
  display: block;
  color: #64748b;
}

.stat-card strong {
  display: block;
  margin-top: 10px;
  font-size: 32px;
  letter-spacing: -0.04em;
  color: #0f172a;
}

.stat-card--teal::after { background: #0f766e; }
.stat-card--blue::after { background: #2563eb; }
.stat-card--cyan::after { background: #0891b2; }
.stat-card--orange::after { background: #ea580c; }
.stat-card--yellow::after { background: #ca8a04; }
.stat-card--green::after { background: #16a34a; }
.stat-card--violet::after { background: #7c3aed; }
.stat-card--red::after { background: #dc2626; }
</style>
