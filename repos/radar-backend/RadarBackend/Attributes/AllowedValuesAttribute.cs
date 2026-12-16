using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Attributes
{
    [AttributeUsage(AttributeTargets.Field | AttributeTargets.Parameter | AttributeTargets.Property, AllowMultiple = false)]
    public class AllowedValuesAttribute : ValidationAttribute
    {
        private readonly string[] _allowedValues;

        public AllowedValuesAttribute(params string[] allowedValues)
        {
            _allowedValues = allowedValues;
        }

        protected override ValidationResult IsValid(object value, ValidationContext validationContext)
        {
            if (value == null)
            {
                return ValidationResult.Success;
            }
            var valueAsString = value.ToString();
            if (_allowedValues.Any(allowedValue => allowedValue.Equals(valueAsString, StringComparison.OrdinalIgnoreCase)))
            {
                return ValidationResult.Success;
            }
            var errorMessage =
                $"The value '{valueAsString}' for '{validationContext.MemberName}' is not allowed. Allowed values are: {string.Join(", ", _allowedValues)}.";
            return new ValidationResult(errorMessage);
        }
    }
}
