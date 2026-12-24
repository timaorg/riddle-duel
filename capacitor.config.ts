import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'ru.tima.duelzagadok',
  appName: 'Дуэль загадок',
  webDir: 'www',
  server: {
    androidScheme: 'https',
    cleartext: false
  }
};

export default config;
