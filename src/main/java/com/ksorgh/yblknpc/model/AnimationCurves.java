package com.ksorgh.yblknpc.model;

import com.google.gson.*;
import java.util.*;
import java.util.function.DoubleBinaryOperator;

/** Numeric Bedrock channels, pre/post keyframes, linear/Catmull-Rom interpolation and bounded common Molang math. */
public final class AnimationCurves {
    public record Context(double time,double speed,double age) { }
    private interface Expression {double value(Context context);}
    private static final Map<String,Expression> EXPRESSIONS=new HashMap<>();
    private record Frame(double time,JsonElement pre,JsonElement post,boolean smooth) { }
    public static final class Curve {
        private final List<Frame> frames;
        private final double fallback;
        public Curve(JsonElement data,double fallback){
            this.fallback=fallback;List<Frame> values=new ArrayList<>();
            if(data!=null&&data.isJsonObject()&&!data.getAsJsonObject().has("vector")&&!data.getAsJsonObject().has("pre")&&!data.getAsJsonObject().has("post")) {
                for(var entry:data.getAsJsonObject().entrySet())try{values.add(frame(Double.parseDouble(entry.getKey()),entry.getValue()));}catch(NumberFormatException ignored){ }
            }else if(data!=null)values.add(frame(0,data));
            values.sort(Comparator.comparingDouble(Frame::time));frames=List.copyOf(values);
        }
        public double[] sample(double time,Context context){
            if(frames.isEmpty())return new double[]{fallback,fallback,fallback};
            if(time<=frames.get(0).time)return vector(frames.get(0).pre,context,fallback);
            int right=1;while(right<frames.size()&&frames.get(right).time<time)right++;
            if(right>=frames.size())return vector(frames.get(frames.size()-1).post,context,fallback);
            Frame left=frames.get(right-1),next=frames.get(right);
            double u=(time-left.time)/Math.max(1E-9,next.time-left.time);
            double[] a=vector(left.post,context,fallback),b=vector(next.pre,context,fallback),result=new double[3];
            boolean smooth=left.smooth||next.smooth;
            double[] p=smooth?vector(frames.get(Math.max(0,right-2)).post,context,fallback):a;
            double[] q=smooth?vector(frames.get(Math.min(frames.size()-1,right+1)).pre,context,fallback):b;
            for(int i=0;i<3;i++)result[i]=smooth?0.5*((2*a[i])+(-p[i]+b[i])*u+(2*p[i]-5*a[i]+4*b[i]-q[i])*u*u+(-p[i]+3*a[i]-3*b[i]+q[i])*u*u*u):a[i]+(b[i]-a[i])*u;
            return result;
        }
    }
    private static Frame frame(double time,JsonElement value){
        if(value.isJsonObject()) {
            JsonObject object=value.getAsJsonObject();JsonElement vector=object.has("vector")?object.get("vector"):object.get("post");
            return new Frame(time,object.has("pre")?object.get("pre"):vector,object.has("post")?object.get("post"):vector,
                    ModelDefinition.string(object,"lerp_mode","linear").equals("catmullrom"));
        }
        return new Frame(time,value,value,false);
    }
    public static double[] vector(JsonElement value,Context context,double fallback){
        double[] result={fallback,fallback,fallback};if(value==null||value.isJsonNull())return result;
        for(int i=0;i<3;i++) {
            JsonElement element=value.isJsonArray()?(value.getAsJsonArray().size()>i?value.getAsJsonArray().get(i):null):value;
            if(element==null||!element.isJsonPrimitive())continue;
            try{result[i]=element.getAsDouble();}catch(NumberFormatException exception){result[i]=evaluate(element.getAsString(),context);}
            if(!Double.isFinite(result[i]))result[i]=fallback;result[i]=Math.max(-100000,Math.min(100000,result[i]));
        }
        return result;
    }
    public static double evaluate(String text,Context context){
        if(text.length()>1024)return 0;
        if(EXPRESSIONS.size()>4096)EXPRESSIONS.clear();
        Expression expression=EXPRESSIONS.computeIfAbsent(text,key->{try{return new Parser(key.toLowerCase(Locale.ROOT).replace("return ","").replace(";","")).parse();}catch(RuntimeException exception){return ignored->0;}});
        double value=expression.value(context);return Double.isFinite(value)?value:0;
    }
    private static final class Parser {
        final String text;int at,depth;
        Parser(String text){this.text=text;}
        Expression parse(){Expression e=compare();space();if(at!=text.length())throw new IllegalArgumentException();return e;}
        Expression compare(){Expression a=sum();for(String op:List.of("<=",">=","==","!=","<",">"))if(take(op)){Expression b=sum();return binary(a,b,switch(op){case "<="->(x,y)->x<=y?1:0;case ">="->(x,y)->x>=y?1:0;case "=="->(x,y)->x==y?1:0;case "!="->(x,y)->x!=y?1:0;case "<"->(x,y)->x<y?1:0;default->(x,y)->x>y?1:0;});}return a;}
        Expression sum(){Expression a=product();while(true){if(take("+"))a=binary(a,product(),(x,y)->x+y);else if(take("-"))a=binary(a,product(),(x,y)->x-y);else return a;}}
        Expression product(){Expression a=atom();while(true){if(take("*"))a=binary(a,atom(),(x,y)->x*y);else if(take("/"))a=binary(a,atom(),(x,y)->y==0?0:x/y);else if(take("%"))a=binary(a,atom(),(x,y)->y==0?0:x%y);else return a;}}
        Expression atom(){
            if(++depth>64)throw new IllegalArgumentException();
            try{
                if(take("-")){Expression a=atom();return c->-a.value(c);}if(take("+"))return atom();
                if(take("(")){Expression a=compare();if(!take(")"))throw new IllegalArgumentException();return a;}
                space();int start=at;
                if(at<text.length()&&(Character.isDigit(text.charAt(at))||text.charAt(at)=='.')){
                    while(at<text.length()&&(Character.isDigit(text.charAt(at))||text.charAt(at)=='.'))at++;
                    if(at<text.length()&&text.charAt(at)=='e'){at++;if(at<text.length()&&(text.charAt(at)=='+'||text.charAt(at)=='-'))at++;while(at<text.length()&&Character.isDigit(text.charAt(at)))at++;}
                    double number=Double.parseDouble(text.substring(start,at));return c->number;
                }
                while(at<text.length()&&(Character.isLetterOrDigit(text.charAt(at))||"._".indexOf(text.charAt(at))>=0))at++;
                if(start==at)throw new IllegalArgumentException();String name=text.substring(start,at);
                if(take("(")){
                    List<Expression> args=new ArrayList<>();if(!take(")")){do{args.add(compare());}while(take(","));if(!take(")"))throw new IllegalArgumentException();}
                    return c->{double a=args.isEmpty()?0:args.get(0).value(c),b=args.size()>1?args.get(1).value(c):0,d=args.size()>2?args.get(2).value(c):0;return switch(name){
                        case "math.sin"->Math.sin(Math.toRadians(a));case "math.cos"->Math.cos(Math.toRadians(a));case "math.abs"->Math.abs(a);case "math.sqrt"->Math.sqrt(Math.max(0,a));
                        case "math.floor"->Math.floor(a);case "math.ceil"->Math.ceil(a);case "math.min"->Math.min(a,b);case "math.max"->Math.max(a,b);case "math.clamp"->Math.max(b,Math.min(d,a));
                        case "math.lerp"->a+(b-a)*d;case "math.pow"->Math.pow(a,b);default->0;};};
                }
                return c->switch(name){case "query.anim_time","q.anim_time"->c.time;case "query.life_time","q.life_time"->c.age;case "query.modified_move_speed","q.modified_move_speed"->c.speed;case "math.pi"->Math.PI;default->0;};
            }finally{depth--;}
        }
        boolean take(String token){space();if(text.startsWith(token,at)){at+=token.length();return true;}return false;}
        void space(){while(at<text.length()&&Character.isWhitespace(text.charAt(at)))at++;}
        static Expression binary(Expression a,Expression b,DoubleBinaryOperator operator){return c->operator.applyAsDouble(a.value(c),b.value(c));}
    }
}
