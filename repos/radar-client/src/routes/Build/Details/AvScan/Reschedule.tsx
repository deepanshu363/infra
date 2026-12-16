import { Button } from 'react-bootstrap';
import { ButtonText } from './ButtonText';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { NoPermission } from '../../../Auth/NoPermission';
import { RESCHEDULE_AV_SCAN } from '../../../../redux/slices/build';
import { RESCHEDULE_AV_SCAN_API } from '../../../../redux/epics/build/rescheduleAvScanEpic';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const Reschedule = () => {
  const disabled = useAppSelector(
    state =>
      state.build.reschedulingAvScan ||
      !state.build.record.data.ArtifactoryURL ||
      (Boolean(state.build.record.data.AVScanStatus) &&
        state.build.record.data.AVScanStatus != 'Failed'),
  );
  const dispatch = useDispatch();
  return (
    <>
      <NoPermission
        item="the av scan for this build"
        apis={[RESCHEDULE_AV_SCAN_API]}
        productId={state => state.build.report.data.ProductId}
      />
      <IfAllowed
        api={RESCHEDULE_AV_SCAN_API}
        productId={state => state.build.report.data.ProductId}
      >
        <Button
          style={{ width: '100%' }}
          variant="primary"
          disabled={disabled}
          onClick={() => dispatch(RESCHEDULE_AV_SCAN())}
        >
          <ButtonText />
        </Button>
      </IfAllowed>
    </>
  );
};
