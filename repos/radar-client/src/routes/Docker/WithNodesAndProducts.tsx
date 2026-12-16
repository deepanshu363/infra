import { WithChildrenProps } from '../Utility/WithChildrenProps';
import { WithLoading } from '../Utility/WithLoading';

/**
 * Display the status of loading of docker nodes and radar products
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithNodesAndProducts = ({ children }: WithChildrenProps) => (
  <WithLoading
    what="docker nodes"
    selector={state => state.docker.fetchingNodes}
    error={state => state.docker.fetchingNodesError}
    style={{ margin: 0 }}
  >
    <WithLoading
      what="products"
      selector={state => state.launchpad.fetchingProducts}
      error={state => state.launchpad.error}
      style={{ margin: 0 }}
    >
      {children}
    </WithLoading>
  </WithLoading>
);
