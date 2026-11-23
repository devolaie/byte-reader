package ovh.devolaie.bytereader.exception;

public class CompileException extends ParseException{
    public CompileException(String message){ super(message); }
    public CompileException(String message, Throwable cause) { super(message, cause); }
}
