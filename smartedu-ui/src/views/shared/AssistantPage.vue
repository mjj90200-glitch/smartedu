<template>
  <div class="assistant-page">
    <AIChatAssistant embedded />
  </div>
</template>

<script setup lang="ts">
import AIChatAssistant from '@/components/ai/AIChatAssistant.vue'
</script>

<style scoped>
.assistant-page {
  height: calc(100vh - 60px);
  padding: 16px;
  box-sizing: border-box;
  display: flex;
  justify-content: center;
  align-items: flex-start;
}
</style>
