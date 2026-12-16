import { App } from './routes/App';
import { createRoot } from 'react-dom/client';

// // Uncomment all the below lines
// // to enable network mocking.
// import { setupWorker } from 'msw/browser';
// import { handlers } from './test/network';
// async function enableMocking() {
//   return setupWorker(...handlers).start();
// }

// enableMocking().then(() => {
const container = document.getElementById('root');
const root = createRoot(container!);
root.render(<App />);
// });
