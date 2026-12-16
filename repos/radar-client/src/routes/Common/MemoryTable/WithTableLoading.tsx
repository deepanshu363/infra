import { useTableContext } from './hooks/useTableContext';
import { useTableData } from './hooks/useTableData';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';
import { WithError } from './WithError';
import { WithLoading } from '../../Utility/WithLoading';

/**
 * Shows the loading/error screens, but only if no data is available.
 * When data is available, the loading state is handled by the refresh functionality.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithTableLoading = ({ children }: WithChildrenProps) => {
  const context = useTableContext();
  const haveData = useTableData(data => data.length > 0);
  if (haveData) {
    return <WithError>{children}</WithError>;
  } else {
    return (
      <WithLoading
        what={context.id}
        error={context.selectors.error}
        selector={context.selectors.fetching}
      >
        {children}
      </WithLoading>
    );
  }
};
