import { Button } from 'react-bootstrap';
import { ButtonText } from './ButtonText';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { NoPermission } from '../../../Auth/NoPermission';
import { RETAIN } from '../../../../redux/slices/build';
import { RETAIN_PERMANENTLY_API } from '../../../../redux/epics/build/retainEpic';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const Retain = () => {
  const disabled = useAppSelector(
    state =>
      state.build.retainingBuild ||
      !state.build.record.data.isRetainable ||
      Boolean(state.build.record.data.RetainPermanently),
  );
  const dispatch = useDispatch();
  return (
    <>
      <NoPermission
        item="this build"
        apis={[RETAIN_PERMANENTLY_API]}
        productId={state => state.build.report.data.ProductId}
      />
      <IfAllowed
        api={RETAIN_PERMANENTLY_API}
        productId={state => state.build.report.data.ProductId}
      >
        <Button
          style={{ width: '100%' }}
          variant="primary"
          disabled={disabled}
          onClick={() => dispatch(RETAIN())}
        >
          <ButtonText />
        </Button>
      </IfAllowed>
    </>
  );
};
