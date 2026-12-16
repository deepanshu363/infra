import { Artifacts } from './Artifacts';
import { AvScan } from './AvScan';
import { Parameters } from './Parameters';
import { Record } from './Record/Record';
import { Stages } from './Stages';

export const Details = () => (
  <div style={{ marginBottom: 15 }}>
    <Record />
    <div style={{ display: 'flex', flexWrap: 'wrap' }}>
      <Artifacts />
      <AvScan />
      <Stages />
      <Parameters />
    </div>
  </div>
);
