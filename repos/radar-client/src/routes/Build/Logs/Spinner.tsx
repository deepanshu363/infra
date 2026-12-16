import { FaSpinner } from 'react-icons/fa';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithStyleProps } from '../../Utility/WithStyleProps';

/**
 * Displays the spinner at the  bottom of the console log
 * if the build is in progress.
 *
 * @param props The component props
 * @param props.style The style to apply to the row
 */
export const Spinner = ({ style }: WithStyleProps) => {
  const more = useAppSelector(state => state.logs.more);
  if (!more) {
    return null;
  }
  return (
    <div style={{ ...style, height: 40, fontSize: 20 }}>
      <FaSpinner className="icon-spin" />
    </div>
  );
};
