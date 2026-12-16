import { FunctionComponent } from 'react';
import { ListChildComponentProps } from 'react-window';
import { Row } from './Row';
import { Spinner } from './Spinner';
import { useAppSelector } from '../../../hooks/useSelector';

/**
 * The `FixedSizeList` render this component as a child for each row of the console log.
 * The last row of the log is a spinner, if the build is still in progress.
 *
 * @param props The component props
 * @param props.index The row number
 * @param props.style The style to apply to the row
 */
export const RowWithSpinner: FunctionComponent<ListChildComponentProps> = ({ index, style }) => {
  const { top, left, right, position, height } = style;
  const isSpinner = useAppSelector(state => state.logs.lines.length === index);
  if (isSpinner) {
    return <Spinner style={{ top, left, right, position, height }} />;
  } else {
    return <Row index={index} style={{ top, left, right, position, height }} />;
  }
};
