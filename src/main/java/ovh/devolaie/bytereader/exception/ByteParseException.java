package ovh.devolaie.bytereader.exception;

public class ByteParseException extends RuntimeException{
    public ByteParseException(String message){
        super(message, null, /*enableSuppression*/ false, /*writableStackTrace*/ false);
    }

    // suppress stack trace - guard for rapid stack trace creation on parse failure
    @Override
    public synchronized Throwable fillInStackTrace(){
        return this;
    }
}
