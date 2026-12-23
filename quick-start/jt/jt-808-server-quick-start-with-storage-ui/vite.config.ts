import {defineConfig} from 'vite'
import vue from '@vitejs/plugin-vue'
import {frontendNotices} from '../../../build-script/license/frontend-notices.mjs'
import UnoCSS from 'unocss/vite'

// https://vite.dev/config/
export default defineConfig({
    plugins: [frontendNotices(), vue(), UnoCSS()],
    server: {
        host: '0.0.0.0',
        proxy: {
            '/dashboard-ui': 'http://localhost:8888',
            '/dashboard-api': 'http://localhost:8888',
            '/api/jt-808-quick-start-with-storage': 'http://localhost:8888',
        },
    }
})
