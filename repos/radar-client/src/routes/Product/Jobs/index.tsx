import { FETCH_GITHUB_INSTANCES } from '../../../redux/slices/jobs';
import { FETCH_PRODUCTS } from '../../../redux/slices/launchpad';
import { JobsTable } from './JobsTable';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithLoading } from '../../Utility/WithLoading';

export const Jobs = () => {
  const dispatch = useDispatch();
  useEffect(() => {
    dispatch(FETCH_PRODUCTS());
    dispatch(FETCH_GITHUB_INSTANCES());
  }, [dispatch]);
  return (
    <WithLoading
      what="products"
      selector={state => state.launchpad.fetchingProducts}
      error={state => state.launchpad.error}
    >
      <WithLoading
        what="github instances"
        selector={state => state.jobs.githubInstances.fetching}
        error={state => state.jobs.githubInstances.error}
      >
        <JobsTable />
      </WithLoading>
    </WithLoading>
  );
};
