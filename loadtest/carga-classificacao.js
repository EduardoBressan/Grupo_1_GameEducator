// RNF01: 300 usuarios simultaneos classificando, com p95 <= 2 s.
// Roda pelo compose:   docker compose --profile loadtest run --rm k6
// (o resumo vai para docs/arquitetura/evidencias/af-rnf01/resumo-k6.json)
import http from 'k6/http';
import { check } from 'k6';
import { Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const INDISPONIVEL = new Rate('classificacao_indisponivel');

export const options = {
    scenarios: {
        usuarios: {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '20s', target: 300 }, // sobe ate 300 usuarios
                { duration: '60s', target: 300 }, // mantem 300 simultaneos
                { duration: '10s', target: 0 },
            ],
        },
    },
    thresholds: {
        // O criterio do requisito: se estourar, o k6 sai com erro e o resumo mostra a falha.
        'http_req_duration{endpoint:classificacao}': ['p(95)<2000'],
        'http_req_failed{endpoint:classificacao}': ['rate<0.01'],
        classificacao_indisponivel: ['rate<0.01'], // 200 "INDISPONIVEL" tambem conta como falha de carga
    },
};

export function setup() {
    const login = http.post(`${BASE_URL}/api/v1/auth/login`,
        JSON.stringify({ email: 'admin@empresa.com', senha: 'admin123' }),
        { headers: { 'Content-Type': 'application/json' } });
    check(login, { 'login 200': (r) => r.status === 200 });
    const alunos = http.get(`${BASE_URL}/api/alunos`, { headers: { Authorization: `Bearer ${login.json('token')}` } });
    return { token: login.json('token'), ids: alunos.json().map((a) => a.id) };
}

export default function (dados) {
    const id = dados.ids[Math.floor(Math.random() * dados.ids.length)];
    const resposta = http.post(
        `${BASE_URL}/api/v1/colaboradores/${id}/classificacao`,
        JSON.stringify({
            mesesExperiencia: Math.floor(Math.random() * 60),
            horasEstudoSemana: Math.floor(Math.random() * 30),
            conheceRest: Math.random() > 0.5,
            conheceBd: Math.random() > 0.5,
        }),
        {
            headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${dados.token}` },
            tags: { endpoint: 'classificacao' },
        });
    const ok = check(resposta, {
        'status 200': (r) => r.status === 200,
        'classificado pelo modelo': (r) => r.json('origem') === 'ML',
    });
    INDISPONIVEL.add(!ok);
}
