import { List } from '../Common/List/List';
import { SET_SELECTED_BRANCH } from '../../redux/slices/buildNow';
import { WithLoading } from '../Utility/WithLoading';

/**
 * Displays the list of branches for a job
 */
export const Branches = () => {
  return (
    <WithLoading
      what="branches"
      selector={state => state.jobs.branches.fetching}
      error={state => state.jobs.branches.error}
      style={{ margin: 20 }}
    >
      <List
        what={['branch', 'branches']}
        select={SET_SELECTED_BRANCH}
        selected={state => state.buildNow.branch}
        selector={state => state.jobs.branches.data}
        label={b => b}
        value={b => b}
      />
    </WithLoading>
  );
};
