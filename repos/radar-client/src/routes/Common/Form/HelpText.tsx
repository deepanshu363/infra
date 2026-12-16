import { ControlHelp, LabelHelp } from './WithLabel';

type HelpTextProps = {
  value: ControlHelp;
};

export const HelpText = ({ value }: HelpTextProps) => {
  if ((value as LabelHelp)?.content) {
    return <>{(value as LabelHelp).content}</>;
  } else {
    return <>{value}</>;
  }
};
