import { Cell } from '../../Common/Cell';
import { ConfluenceLink } from '../../../Common/ConfluenceLink';
import { help } from '../help';
import { LongValue } from '../../Common/LongValue';
import { Reschedule } from './Reschedule';
import { Section } from '../../Common/Section';
import { ShowUnless } from '../../../Utility/Show';
import { useAppSelector } from '../../../../hooks/useSelector';

export const AvScan = () => {
  const status = useAppSelector(state => state.build.record.data.AVScanStatus);
  const error = useAppSelector(state => state.build.record.data.AvScanError);
  const version = useAppSelector(state => state.build.record.data.AvScanDatVersion);
  return (
    <ShowUnless value={state => Boolean(state.build.record.error || state.build.record.fetching)}>
      <Section help={help.av} title="Av scan details">
        <Cell title="Status" help={help.avStatus}>
          {status ?? 'N/A'}
        </Cell>
        <Cell title="DAT version" help={help.avDat}>
          {version}
        </Cell>
        <Cell title="Error" help={help.avError}>
          <LongValue title="Av scan error">{error}</LongValue>
        </Cell>
        <div style={{ padding: '7px 15px' }}>
          The av scan can be re-scheduled if it fails to start or exits with an error.
        </div>
        <div style={{ padding: '7px 15px' }}>
          <Reschedule />
        </div>
        <div style={{ textAlign: 'right', padding: '0 15px 7px 15px', marginBottom: 15 }}>
          <ConfluenceLink icon url="AV_SCAN">
            View av scan documentation
          </ConfluenceLink>
        </div>
      </Section>
    </ShowUnless>
  );
};
