import AnimatedEllipses from '../Common/AnimatedEllipses';
import { CSSProperties, ReactNode } from 'react';
import { Message } from '../Common/Message';
import { RootState } from '../../redux/store';
import { useAppSelector } from '../../hooks/useSelector';

export type WithLoadingProps = {
  children: ReactNode;
  selector: (state: RootState) => boolean;
  error: (state: RootState) => string;
  what: string;
  style?: CSSProperties;
};

/**
 * A simple way to manage the lifecycle of loading data from the backend.
 *
 * @param props The component props
 * @param props.children The wrapped components to display after loading
 * @param props.selector Redux selector that returns `true` when loading
 * @param props.error  Redux selector that returns an error message
 * @param props.what The name of what you are loading. E.g.: 'list of products'
 * @param props.style Additional CSS style over-rides
 */
export const WithLoading = ({ children, selector, error, what, style = {} }: WithLoadingProps) => {
  const message = useAppSelector(error);
  const loading = useAppSelector(selector);
  if (loading) {
    return (
      <div className="text-secondary" style={{ margin: 15, ...style }}>
        <i>
          Loading {what}
          <AnimatedEllipses />
        </i>
      </div>
    );
  } else if (message) {
    return (
      <div style={{ margin: 15, ...style }}>
        <Message variant="danger" style={{ margin: 0 }}>
          <p>An error occurred while loading {what}.</p>
          <small>{message}</small>
        </Message>
      </div>
    );
  } else {
    return <>{children}</>;
  }
};
