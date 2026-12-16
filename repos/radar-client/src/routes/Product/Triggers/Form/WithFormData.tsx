import { WithChildrenProps } from '../../../Utility/WithChildrenProps';
import { WithLoading } from '../../../Utility/WithLoading';

/**
 * Wrapper for the edit trigger form that hides the form while
 * all the necessary data is being loaded or if there are any errors
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithFormData = ({ children }: WithChildrenProps) => (
  <WithLoading
    what="products"
    error={state => state.launchpad.error}
    selector={state => state.launchpad.fetchingProducts}
    style={{ margin: 0 }}
  >
    <WithLoading
      what="jobs"
      error={state => state.jobs.jobs.error}
      selector={state => state.jobs.jobs.fetching}
      style={{ margin: 0 }}
    >
      <WithLoading
        what="milestones"
        error={state => state.launchpad.error}
        selector={state => state.launchpad.fetchingMilestones}
        style={{ margin: 0 }}
      >
        {children}
      </WithLoading>
    </WithLoading>
  </WithLoading>
);
