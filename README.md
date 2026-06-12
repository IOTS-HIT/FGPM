Inplement of FGPM: Faster Gradual Pattern Mining

The raw dataset used by the algorithms is located in dataset/rawData/. The core algorithms are in src/algorithm/.

To run different algorithms from src/Main.java, execute the following commands:

javac -cp lib/RoaringBitmap-1.3.0.jar -d out src/core/*.java src/algorithm/*.java src/io/*.java src/util/*.java src/Main.java
java -cp out:lib/RoaringBitmap-1.3.0.jar Main
