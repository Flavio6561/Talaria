import {defineConfig} from 'vite'
import react from '@vitejs/plugin-react'
import basicSsl from '@vitejs/plugin-basic-ssl';

export default defineConfig({
    plugins: [react(), basicSsl()],
    server: {
        https: true,
        port: 60670,
        strictPort: true,
        allowedHosts: [
            'vm.polofermigiorgi.it'
        ],
        proxy: {
            '/api': {
                target: 'https://localhost:60690',
                secure: false,
                changeOrigin: true,
            }
        }
    }
})