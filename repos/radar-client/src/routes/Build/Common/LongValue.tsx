import { FakeLink } from '../../Utility/FakeLink';
import { SHOW_POPUP_MODAL } from '../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

type LongValueProps = {
  size?: number;
  title: string;
  children: string;
};

/**
 * Displays a long text value or a truncated value with
 * a link to modal where the entire value can be viewed,
 * if the value exceeds the size limit.
 *
 * @param props The component props
 * @param props.size The maximum value length before truncating
 * @param props.title The title to show in the modal
 * @param props.children The value to show
 */
export const LongValue = ({ title, children, size = 50 }: LongValueProps) => {
  const dispatch = useDispatch();
  if (!children) {
    return <>{'\u2013'}</>;
  } else if (children.length < size) {
    return <>{children}</>;
  } else {
    return (
      <FakeLink
        onClick={() =>
          dispatch(
            SHOW_POPUP_MODAL({
              title,
              message: <pre style={{ whiteSpace: 'pre-wrap' }}>{children}</pre>,
            }),
          )
        }
      >
        {children.substring(0, size)}&hellip;
      </FakeLink>
    );
  }
};
