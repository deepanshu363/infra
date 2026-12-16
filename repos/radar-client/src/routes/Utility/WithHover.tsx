import { CSSProperties, ReactNode, useState } from 'react';
import { MdHelpOutline } from 'react-icons/md';
import { ShowIf } from './Show';

type WithHoverProps = {
  children?: ReactNode;
  style?: CSSProperties;
  trigger?: ReactNode;
  triggerStyle?: CSSProperties;
};

const defaultStyle: CSSProperties = {
  position: 'absolute',
  zIndex: 1000,
  width: 400,
  backgroundColor: undefined,
  borderRadius: 5,
  boxShadow: '0 10px 20px rgba(0,0,0,0.25)',
  fontSize: 13,
  top: 25,
  left: 18,
};

/**
 * A basic pop-up that is show when a component is hovered
 *
 * @param props The component props
 * @param props.children The content to show in the pop-up
 * @param props.style Optional style over-rides for the pop-up
 * @param props.trigger Optional trigger element. Defaults to a help icon
 * @param props.triggerStyle Optional style over-rides for the trigger element
 */
export const WithHover = ({ children, style, trigger, triggerStyle }: WithHoverProps) => {
  const [hovered, setHovered] = useState(false);
  if (!children) {
    return null;
  }
  if (!trigger) {
    trigger = (
      <span className="text-warning" style={{ cursor: 'help' }}>
        <MdHelpOutline />
      </span>
    );
  }
  return (
    <>
      <span
        style={triggerStyle}
        onMouseEnter={() => setHovered(true)}
        onMouseLeave={() => setHovered(false)}
      >
        {trigger}
      </span>
      <ShowIf value={hovered}>
        <div className="text-body border border-gray bg-body" style={{ ...defaultStyle, ...style }}>
          <div style={{ margin: 10 }}>{children}</div>
        </div>
      </ShowIf>
    </>
  );
};
