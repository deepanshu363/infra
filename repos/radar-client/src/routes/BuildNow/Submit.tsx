import { BUILD_NOW } from '../../redux/slices/buildNow';
import { ButtonWithLoading } from '../Common/ButtonWithLoading';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Submit button for the "build now" wizard
 */
export const Submit = () => {
  const dispatch = useDispatch();
  const canSubmit = useAppSelector(
    state =>
      !state.buildNow.url &&
      !state.jobs.parameters.fetching &&
      state.buildNow.id > 0 &&
      (!state.buildNow.multibranch || (state.buildNow.multibranch && state.buildNow.branch !== '')),
  );
  if (canSubmit) {
    return (
      <ButtonWithLoading
        id="ok"
        disabled={state => state.buildNow.building}
        onClick={() => dispatch(BUILD_NOW())}
      >
        OK
      </ButtonWithLoading>
    );
  }
  return null;
};
