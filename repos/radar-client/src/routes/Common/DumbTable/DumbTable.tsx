import { RootState } from '../../../redux/store';
import { DumbTableContents, DumbTableContentsProps } from './DumbTableContents';
import { WithLoading } from '../../Utility/WithLoading';

export type DumbTableProps<T> = DumbTableContentsProps<T> & {
  fetching: (state: RootState) => boolean;
  error: (state: RootState) => string;
};

/**
 * Dumps some data on the screen in a table.
 * Handles displaying the loading and error states,
 * as well as display of empty data sets.
 *
 * @param props The component props
 * @param props.action Optional callback to dispatch an action when a row is clicked
 * @param props.columns The list of column specifications
 * @param props.item A string that describes the kind of objects that are displayed
 * @param props.data This redux selector returns the data
 * @param props.fetching This redux selector returns true if the data is being fetched
 * @param props.error This redux selector returns true if an error occurred while fetching the data
 */
export const DumbTable = <T,>({
  action,
  columns,
  item,
  data,
  fetching,
  error,
  marginBottom,
}: DumbTableProps<T>) => (
  <WithLoading what={item} selector={fetching} error={error}>
    <DumbTableContents
      action={action}
      item={item}
      data={data}
      columns={columns}
      marginBottom={marginBottom}
    />
  </WithLoading>
);
