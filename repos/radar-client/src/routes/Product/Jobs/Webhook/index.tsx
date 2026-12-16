import { FETCH_BRANCHES, FETCH_PARAMETERS } from '../../../../redux/slices/jobs';
import { Parameters } from './Parameters/Parameters';
import { RESET } from '../../../../redux/slices/webhook';
import { Url } from './Url';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithBranches } from './WithBranches';
import { WithLoading } from '../../../Utility/WithLoading';

export const Webhook = () => {
  const dispatch = useDispatch();
  const isMultiBranch = useAppSelector(
    state => state.jobs.jobs.data.find(j => j.Id === state.webhook.id)?.Type === 'mb pipeline',
  );
  useEffect(() => {
    if (isMultiBranch) {
      dispatch(FETCH_BRANCHES('FROM_WEBHOOK'));
    } else {
      dispatch(FETCH_PARAMETERS('FROM_WEBHOOK'));
    }
    return () => {
      dispatch(RESET());
    };
  }, [dispatch, isMultiBranch]);
  return (
    <WithLoading
      what="branches"
      selector={state => state.jobs.branches.fetching}
      error={state => state.jobs.branches.error}
      style={{ margin: 0 }}
    >
      <WithBranches>
        <WithLoading
          what="parameters"
          selector={state => state.jobs.parameters.fetching}
          error={state => state.jobs.parameters.error}
          style={{ margin: '10px 0' }}
        >
          <Parameters />
        </WithLoading>
        <Url />
      </WithBranches>
    </WithLoading>
  );
};
