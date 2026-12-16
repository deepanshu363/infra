type BooleanFieldProps = {
  value: boolean;
};

export const BooleanField = ({ value }: BooleanFieldProps) => {
  if (value) {
    return <span className="text-success">Yes</span>;
  } else {
    return <span className="text-danger">No</span>;
  }
};
