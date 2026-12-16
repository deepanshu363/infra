import { ColoredMilestone } from '../../Build/Common/ColoredMilestone';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';

export type SubtitleProps = {
  subtitle?: (state: RootState) => string | number;
  item?: string;
};

/**
 * Displays a text under the title of a `HashTab`
 * with a status string or the count of a type of `item`.
 *
 * @param props The component props
 * @param props.subtitle The component props
 * @param props.item The type of item we are displaying the count for,
 *                   if the subtitle redux selector returns a number
 */
export const Subtitle = ({ subtitle, item }: SubtitleProps) => {
  const value = useAppSelector(typeof subtitle === 'undefined' ? () => undefined : subtitle);
  if (typeof value === 'string') {
    return <ColoredMilestone>{value}</ColoredMilestone>;
  } else if (typeof value === 'number') {
    if (value === 0) {
      return <>{'\u2013'}</>;
    }
    if (value > 1) {
      item += 's';
    }
    return (
      <>
        {value} {item}
      </>
    );
  } else {
    return <>{'\u2013'}</>;
  }
};
