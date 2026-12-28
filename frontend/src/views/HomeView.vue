<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { fetchApiHealth, type HealthResponse } from '@/services/api';

const apiHealth = ref<HealthResponse | null>(null);
const apiError = ref<string | null>(null);

onMounted(async () => {
  try {
    apiHealth.value = await fetchApiHealth();
  } catch (err) {
    apiError.value = err instanceof Error ? err.message : 'Backend indisponível';
  }
});
</script>

<template>
  <main class="shell">
    <section class="card">
      <p class="eyebrow">WELFLOW</p>
      <h1>Your wealth in motion.</h1>
      <p class="subtitle">
        Estrutura inicial pronta. Próximo passo: modelagem Flyway (Issue #2) e autenticação segura (Issue #3).
      </p>

      <div class="status-box" :data-online="Boolean(apiHealth)">
        <span class="dot" />
        <span v-if="apiHealth">
          API conectada: <strong>{{ apiHealth.service }}</strong> ({{ apiHealth.status }})
        </span>
        <span v-else-if="apiError">
          API offline no momento ({{ apiError }}) — inicie o backend em <code>backend/</code>
        </span>
        <span v-else>Verificando conexão com a API...</span>
      </div>
    </section>
  </main>
</template>

<style scoped>
.shell {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 1.5rem;
  background: #0f172a;
  color: #f8fafc;
  font-family: system-ui, -apple-system, sans-serif;
}

.card {
  max-width: 34rem;
  width: 100%;
  padding: 2rem;
  border-radius: 1rem;
  background: #1e293b;
  border: 1px solid #334155;
}

.eyebrow {
  margin: 0 0 0.5rem;
  font-size: 0.75rem;
  letter-spacing: 0.16em;
  color: #38bdf8;
  font-weight: 700;
}

h1 {
  margin: 0 0 0.75rem;
  font-size: 1.75rem;
}

.subtitle {
  margin: 0 0 1.5rem;
  color: #cbd5e1;
  line-height: 1.5;
}

.status-box {
  display: flex;
  align-items: center;
  gap: 0.625rem;
  padding: 0.75rem 1rem;
  border-radius: 0.5rem;
  background: #0f172a;
  font-size: 0.875rem;
}

.dot {
  width: 0.625rem;
  height: 0.625rem;
  border-radius: 999px;
  background: #f59e0b;
  flex-shrink: 0;
}

.status-box[data-online='true'] .dot {
  background: #22c55e;
}
</style>
