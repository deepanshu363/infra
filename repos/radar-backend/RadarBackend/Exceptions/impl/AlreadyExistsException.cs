namespace RadarBackend.Exceptions.impl
{
    public class AlreadyExistsException : BadRequestException
    {
        public AlreadyExistsException(string item)
            : base($"The {item} already exists.") { }

        public AlreadyExistsException(string item, string name, string field = "name")
            : base($"The {item} with {field} '{name}' already exists.") { }
    }
}
