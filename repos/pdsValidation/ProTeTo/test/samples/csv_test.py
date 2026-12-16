from utils.csv_operation import CsvOperation
from utils.excel_operation import ExcelOperation

with open("C:\\Users\\bthomas\\Desktop\\Config_Ran_TestWrapper_Last_90_Days.csv") as fh:
    output = CsvOperation.read_csv(fh, no_header=False)

print(output)

with open("C:\\Users\\bthomas\\Desktop\\Config_Ran_TestWrapper_Last_90_Days.xlsx", mode='rb') as fh:
    output = ExcelOperation.read_excel(fh, no_header=False)

print(output)
