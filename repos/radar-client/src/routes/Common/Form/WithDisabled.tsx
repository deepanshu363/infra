import { CSSProperties, MouseEventHandler, ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';

type WithDisabledProps = {
  children: ReactNode;
  className?: string;
  onClick?: MouseEventHandler;
  selector: (state: RootState) => boolean;
  style?: CSSProperties;
};

/**
 * Disables every wrapped component
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 * @param props.className Any additional classes to add to the fieldset
 * @param props.onClick The click event handle function
 * @param props.selector Redux selector that will return `true` if the children should be disabled
 * @param props.style Optional style over-rides
 */
export const WithDisabled = ({
  children,
  className,
  onClick,
  selector,
  style = {},
}: WithDisabledProps) => {
  const disabled = useAppSelector(selector);
  return (
    <fieldset className={className} onClick={onClick} disabled={disabled} style={style}>
      {children}
    </fieldset>
  );
};
