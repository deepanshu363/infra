import { Message } from '../Message';
import { some } from '../../../redux/slices/tables/helpers';
import { useTableContext } from './hooks/useTableContext';
import { useTableData } from './hooks/useTableData';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';

/**
 * Displays a message when there is no data to display in the table.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithEmptyTable = ({ children }: WithChildrenProps) => {
  const context = useTableContext();
  const haveData = useTableData(some);
  if (haveData) {
    return <>{children}</>;
  } else {
    return (
      <Message variant="info" style={{ margin: 15, marginTop: 0 }}>
        There are no {context.id} to display.
      </Message>
    );
  }
};
