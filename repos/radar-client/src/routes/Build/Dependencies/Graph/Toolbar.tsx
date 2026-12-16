import { Controls } from './Controls';
import { Legend } from './Legend';

export const Toolbar = () => (
  <div style={{ display: 'flex', flexWrap: 'wrap' }}>
    <Legend />
    <div style={{ display: 'flex', flexGrow: 1 }}></div>
    <Controls />
  </div>
);
