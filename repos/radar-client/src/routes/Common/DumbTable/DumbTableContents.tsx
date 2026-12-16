import { AnyAction } from 'redux';
import { Message } from '../Message';
import { ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { ShowIf } from '../../Utility/Show';
import { Table } from 'react-bootstrap';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithHover } from '../../Utility/WithHover';

type DumbColumn<T> = {
  name: string;
  selector: (row: T) => ReactNode;
  help?: ReactNode;
};

export type DumbTableContentsProps<T> = {
  item: string;
  columns: DumbColumn<T>[];
  data: (state: RootState) => T[];
  action?: (row: T) => AnyAction;
  marginBottom?: number;
};

/**
 * Dumps some data on the screen in a table.
 * Handles displaying of empty data sets.
 *
 * @param props The component props
 * @param props.action Optional callback to dispatch an action when a row is clicked
 * @param props.columns The list of column specifications
 * @param props.item A string that describes the kind of objects that are displayed
 * @param props.data This redux selector returns the data
 */
export const DumbTableContents = <T,>({
  action,
  columns,
  item,
  data,
  marginBottom = 20,
}: DumbTableContentsProps<T>) => {
  const dispatch = useDispatch();
  const rows = useAppSelector(data);
  if (!rows.length) {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no {item} to display.
      </Message>
    );
  }
  return (
    <Table hover striped style={{ marginBottom }}>
      <thead>
        <tr>
          {columns.map((column, index) => (
            <th key={index} style={{ paddingLeft: 15, whiteSpace: 'nowrap' }}>
              <ShowIf value={Boolean(column.help)}>
                <WithHover
                  style={{
                    right: 45,
                    left: undefined,
                    top: 40,
                    fontWeight: 'normal',
                    whiteSpace: 'normal',
                  }}
                  triggerStyle={{ marginRight: 5 }}
                >
                  {column.help}
                </WithHover>
              </ShowIf>
              {column.name}
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {rows.map((row, index) => (
          <tr
            key={index}
            style={{ cursor: action ? 'pointer' : undefined }}
            onClick={() => {
              if (action) {
                dispatch(action(row));
              }
            }}
          >
            {columns.map((column, index) => (
              <td key={index} style={{ paddingLeft: 15 }}>
                {column.selector(row)}
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </Table>
  );
};
