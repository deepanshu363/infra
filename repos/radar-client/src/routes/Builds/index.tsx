import { BuildsError } from './Util/BuildsError';
import { BuildsLoading } from './Util/BuildsLoading';
import { BuildsNotFound } from './Util/BuildsNotFound';
import { BuildsTable } from './BuildsTable';
import { Page } from '../Common/Layout/Page';
import { Reload } from './Reload';
import { SetActivePath } from '../Navigation/SetActivePath';
import { WIDTH } from '../../styles/sizes';

export const Builds = () => {
  return (
    <Page minWidth={WIDTH.regular}>
      <SetActivePath />
      <Reload />
      {/*
        The reason for having the below components side-by-side,
        instead of wrapped around by an `if/else if/else` is
        efficiency of rendering.

        If we pull `state.builds.fetching` into this component,
        the react will force a re-render of this entire
        component when the builds table is refreshed, filtered,
        sorted or paginated. This is competely un-necessary.
        Only a small subset of children of BuildsTable will need
        re-rendering if state is handled correctly.
        */}
      <BuildsTable />
      <BuildsLoading />
      <BuildsNotFound />
      <BuildsError />
    </Page>
  );
};
