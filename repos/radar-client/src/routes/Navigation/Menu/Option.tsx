import { HIDE_MENU } from '../../../redux/slices/navigation';
import { Link, LinkProps } from 'wouter';
import { useDispatch } from 'react-redux';
import { useState } from 'react';

/**
 * An option shown in the Menu drop-down component
 *
 * @param props The component props
 * @param props.children Any children to be displayed inside the option
 * @param props.onClick The click event handler
 * @param props.to The target page to open when the `Option` is clicked
 * @param props.href The target page to open when the `Option` is clicked
 */
export const Option = ({ children, onClick, to, href }: LinkProps) => {
  const dispatch = useDispatch();
  const [hovered, setHovered] = useState(false);
  if (!onClick) {
    onClick = () => dispatch(HIDE_MENU());
  }
  return (
    <Link
      to={to ?? href}
      className={hovered ? 'bg-secondary text-white' : 'bg-dark text-white'}
      style={{
        fontSize: 14,
        cursor: 'pointer',
        border: 0,
        borderRadius: 0,
        padding: 13.5,
        fontWeight: 600,
        display: 'block',
        textDecoration: 'none',
        transition: '150ms all',
        outline: 'none',
      }}
      onClick={onClick}
      onMouseDown={e => e.preventDefault()}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
    >
      {children}
    </Link>
  );
};
