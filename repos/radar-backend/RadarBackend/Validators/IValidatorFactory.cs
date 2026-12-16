namespace RadarBackend.Validators
{
    public interface IValidatorFactory
    {
        IValidator CreateValidator(string typeName);
    }
}
