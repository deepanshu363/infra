import { WithColumnProps } from '../../Common/WithColumnProps';

export const ComparisonOperatorsReference = ({ column }: WithColumnProps) => {
  const operators = {
    Int32: ['=', '<=', '<', '>', '>=', '-', ''],
    DateTime: ['=', '<=', '<', '>', '>=', '-', ''],
    String: ['=', '!', ''],
  };
  const type = column.Name === 'Number' ? 'Int32' : column.Type;
  return (
    <>
      {operators[type]
        .map(op => (
          <span key={column.Name + '-' + op}>
            &nbsp;<code>{op}</code>
          </span>
        ))
        .reduce((prev, curr) => (
          <>
            {prev}, {curr}
          </>
        ))}
    </>
  );
};
