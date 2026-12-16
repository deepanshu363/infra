import { useAppSelector } from '../../../hooks/useSelector';

type RowPartProps = {
  rowIndex: number;
  partIndex: number;
};

/**
 * Displays a part of a row from the console log.
 * It is highlighted if it is a match of the query.
 *
 * @param props The component props
 * @param props.rowIndex The row number
 * @param props.partIndex The part number from the row
 */
export const RowPart = ({ rowIndex, partIndex }: RowPartProps) => {
  const { value, match } = useAppSelector(state => state.logs.lines[rowIndex][partIndex]);
  if (match) {
    return <span className="bg-warning text-dark">{value}</span>;
  } else {
    return <>{value}</>;
  }
};
