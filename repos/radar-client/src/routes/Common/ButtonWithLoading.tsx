import AnimatedEllipses from './AnimatedEllipses';
import { Button } from 'react-bootstrap';
import { ReactNode } from 'react';
import { RootState } from '../../redux/store';
import { useAppSelector } from '../../hooks/useSelector';

type ButtonWithLoadingProps = {
  children: ReactNode;
  className?: string;
  disabled: (state: RootState) => boolean;
  id: string;
  onClick: () => void;
};

/**
 * Renders a button that is disabled while an operation is being performed
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 * @param props.className The css class name to apply to the element
 * @param props.disabled Redux selector that will return `true` if the button should be disabled
 * @param props.id The element id
 * @param props.onClick The click event handler
 */
export const ButtonWithLoading = ({
  children,
  className,
  disabled,
  id,
  onClick,
}: ButtonWithLoadingProps) => {
  const _disabled = useAppSelector(disabled);
  return (
    <Button className={className} id={id} variant="primary" disabled={_disabled} onClick={onClick}>
      {_disabled ? <AnimatedEllipses /> : children}
    </Button>
  );
};
