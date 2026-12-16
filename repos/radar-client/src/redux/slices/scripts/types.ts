export type ScriptsState = {
  fetching: boolean;
  error: string;
  scripts: Script[];
  executing: boolean;
  scriptName: string;
  parameters: { [key: string]: string };
  results: {
    success: ExecutionResult[];
    error: string;
  };
};

export type Script = {
  Name: string;
  Parameters: string[];
};

export type NameValuePair = {
  Name: string;
  Value: string;
};

export type ExecutionResult = SuccessExecutionResult | ErrorExecutionResult;

type SuccessExecutionResult = {
  productId: number;
  error: null;
  result: string;
};

type ErrorExecutionResult = {
  productId: number;
  error: string;
  result: null;
};
