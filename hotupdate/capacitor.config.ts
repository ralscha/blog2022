import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'io.ionic.starter',
  appName: 'hotupdate',
  webDir: 'www/browser',
  plugins: {
    CapacitorUpdater: {
      autoUpdate: false,
      // Web bundles have their own version sequence, independent of the native app.
      builtinMinimum: false,
      statsUrl: '',
    },
  },
};

export default config;
