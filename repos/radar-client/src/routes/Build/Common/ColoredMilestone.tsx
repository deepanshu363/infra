import { valueClassName } from '../../../styles/build';

type ColoredMilestoneProps = {
  children: string;
};

export const ColoredMilestone = ({ children }: ColoredMilestoneProps) => {
  if (!children || !children.trim().length) {
    return <>{'\u2013'}</>;
  } else {
    return (
      <span className={valueClassName(children)} title={children}>
        {children}
      </span>
    );
  }
};
