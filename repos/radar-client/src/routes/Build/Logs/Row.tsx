import { CSSProperties } from 'react';
import { RowPart } from './RowPart';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

type RowProps = {
  index: number;
  style: CSSProperties;
};

/**
 * Displays a row of the console log
 *
 * @param props The component props
 * @param props.index The row number
 * @param props.style The style to apply to the row
 */
export const Row = ({ index, style }: RowProps) => {
  const parts = useAppSelector(state => state.logs.lines[index].map((_, i) => i), shallowEqual);
  const className = useAppSelector(state =>
    state.logs.matches[state.logs.current - 1] === index ? 'bg-info text-dark' : undefined,
  );
  return (
    <div className={className} style={{ ...style, width: 'fit-content' }}>
      {parts.map(partIndex => (
        <RowPart key={partIndex} rowIndex={index} partIndex={partIndex} />
      ))}
    </div>
  );
};
