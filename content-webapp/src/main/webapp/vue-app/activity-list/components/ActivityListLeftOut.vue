<template>
  <div class="activity-list-left-out mt-2">
    <v-btn
      :aria-expanded="expanded ? 'true' : 'false'"
      class="activity-list-left-out-button px-0"
      small
      text
      @click="expanded = !expanded">
      <v-icon
        size="14"
        class="icon-default-color me-2"
        aria-hidden="true">
        fas fa-eye-slash
      </v-icon>
      <span class="text-subtitle text-none">{{ label }}</span>
      <v-icon
        size="12"
        class="icon-default-color ms-2"
        aria-hidden="true">
        {{ expanded ? 'fas fa-chevron-up' : 'fas fa-chevron-down' }}
      </v-icon>
    </v-btn>
    <ul v-if="expanded" class="activity-list-left-out-items ps-0 mb-0">
      <li
        v-for="(item, index) in titled"
        :key="index"
        class="activity-list-left-out-item d-flex align-center py-1">
        <span :title="item.title" class="text-body text-truncate">{{ item.title }}</span>
        <span class="text-subtitle flex-shrink-0 ms-3">{{ $t(`activityList.leftOut.${item.reason}`) }}</span>
      </li>
      <li v-if="hiddenCount" class="activity-list-left-out-hidden text-subtitle py-1">
        {{ hiddenLabel }}
      </li>
    </ul>
  </div>
</template>
<script>
export default {
  props: {
    items: {
      type: Array,
      default: () => [],
    },
  },
  data: () => ({
    expanded: false,
  }),
  computed: {
    label() {
      return this.items.length === 1 ? this.$t('activityList.leftOutOne') : this.$t('activityList.leftOut', {0: this.items.length});
    },
    titled() {
      return this.items.filter(item => item.title);
    },
    hiddenCount() {
      // The server gives no title for an item the manager can't open
      return this.items.length - this.titled.length;
    },
    hiddenLabel() {
      return this.hiddenCount === 1 ? this.$t('activityList.leftOut.hiddenOne') : this.$t('activityList.leftOut.hidden', {0: this.hiddenCount});
    },
  },
};
</script>
